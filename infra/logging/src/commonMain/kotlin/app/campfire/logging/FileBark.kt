// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.Extras
import app.campfire.core.logging.Heartwood
import app.campfire.core.logging.LogPriority
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.time.Clock
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/**
 * A [Heartwood.Bark] that appends every log line to `campfire.log` in [directory], so logs
 * survive the logcat ring buffer being flooded by other apps.
 *
 * Callers only format their line and hand it to a bounded queue; a single writer coroutine
 * appends it and flushes whenever the queue runs dry. When the queue is full the line is
 * dropped and counted, and the writer records how many were lost. The file rolls over at
 * [maxFileBytes] into `campfire.log.1` … `campfire.log.N` ([maxArchives]), oldest deleted.
 * Lines below [minPriority] are skipped: VERBOSE carries Store cache dumps that can run to tens
 * of kilobytes a line and would roll a night of logs away in under half an hour.
 *
 * Writing never throws: a failed write (e.g. storage full) drops that line, reports the first
 * failure to [onWriteError], and the next line tries again from a freshly opened file.
 */
@OptIn(ExperimentalAtomicApi::class)
class FileBark(
  private val directory: Path,
  header: String? = null,
  private val maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES,
  private val maxArchives: Int = DEFAULT_MAX_ARCHIVES,
  private val minPriority: LogPriority = DEFAULT_MIN_PRIORITY,
  queueCapacity: Int = DEFAULT_QUEUE_CAPACITY,
  private val clock: Clock = Clock.System,
  private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
  private val threadName: () -> String = ::currentThreadName,
  private val onWriteError: (Throwable) -> Unit = {},
  dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) : Heartwood.Bark {

  private val queue = Channel<String>(queueCapacity)
  private val dropped = AtomicInt(0)

  // Guards everything below: the writer coroutine and drainBlocking() both write under it.
  private val lock = SynchronizedObject()
  private var sink: Sink? = null
  private var size = 0L
  private var errorReported = false

  private val scope = CoroutineScope(SupervisorJob() + dispatcher)

  private val writer: Job

  init {
    if (header != null) queue.trySend("=== $header ===\n")
    writer = scope.launch {
      for (line in queue) {
        synchronized(lock) {
          writeLocked(line)
          drainLocked()
          flushLocked()
        }
      }
      synchronized(lock) { closeSinkLocked() }
    }
  }

  override fun log(priority: LogPriority, tag: String?, extras: Extras?, message: () -> String) {
    if (priority.priority < minPriority.priority) return
    try {
      val line = formatLine(clock.now(), timeZone(), priority, threadName(), tag, extras, message())
      if (queue.trySend(line).isFailure) dropped.incrementAndFetch()
    } catch (_: Exception) {
      // A log call must never take its caller down.
    }
  }

  /**
   * Writes everything still queued, on the calling thread. For the crash handler: the process
   * is about to die and the writer coroutine may never run again.
   */
  fun drainBlocking() {
    synchronized(lock) {
      drainLocked()
      flushLocked()
    }
  }

  /** Stops accepting lines, writes the ones already queued, and closes the file. */
  suspend fun shutdown() {
    queue.close()
    writer.join()
    scope.cancel()
  }

  private fun drainLocked() {
    while (true) {
      val line = queue.tryReceive().getOrNull() ?: break
      writeLocked(line)
    }
  }

  private fun writeLocked(line: String) {
    val lost = dropped.exchange(0)
    if (lost > 0) {
      appendLocked(
        formatLine(
          clock.now(),
          timeZone(),
          LogPriority.WARN,
          threadName(),
          TAG,
          null,
          "$lost log line(s) dropped: the write queue was full",
        ),
      )
    }
    appendLocked(line)
  }

  private fun appendLocked(text: String) {
    try {
      val bytes = text.encodeToByteArray()
      val out = sinkForLocked(bytes.size)
      out.write(bytes)
      size += bytes.size
    } catch (e: Exception) {
      failLocked(e)
    }
  }

  private fun sinkForLocked(incoming: Int): Sink {
    val current = Path(directory, FILE_NAME)
    if (sink == null) {
      SystemFileSystem.createDirectories(directory)
      size = SystemFileSystem.metadataOrNull(current)?.size ?: 0L
    }
    if (size > 0 && size + incoming > maxFileBytes) {
      rotateLocked(current)
    }
    return sink ?: SystemFileSystem.sink(current, append = true).buffered().also { sink = it }
  }

  private fun rotateLocked(current: Path) {
    closeSinkLocked()
    SystemFileSystem.delete(archive(maxArchives), mustExist = false)
    for (index in maxArchives - 1 downTo 1) {
      val from = archive(index)
      if (SystemFileSystem.exists(from)) SystemFileSystem.atomicMove(from, archive(index + 1))
    }
    if (maxArchives > 0) {
      SystemFileSystem.atomicMove(current, archive(1))
    } else {
      SystemFileSystem.delete(current, mustExist = false)
    }
    size = 0L
  }

  private fun archive(index: Int) = Path(directory, "$FILE_NAME.$index")

  private fun flushLocked() {
    try {
      sink?.flush()
    } catch (e: Exception) {
      failLocked(e)
    }
  }

  private fun failLocked(e: Exception) {
    closeSinkLocked()
    if (!errorReported) {
      errorReported = true
      onWriteError(e)
    }
  }

  private fun closeSinkLocked() {
    val out = sink ?: return
    sink = null
    try {
      out.close()
    } catch (_: Exception) {
      // Already failing; the next write reopens the file.
    }
  }

  companion object {
    const val FILE_NAME = "campfire.log"
    const val DEFAULT_MAX_FILE_BYTES = 5L * 1024 * 1024
    const val DEFAULT_MAX_ARCHIVES = 2
    const val DEFAULT_QUEUE_CAPACITY = 10_000
    val DEFAULT_MIN_PRIORITY = LogPriority.DEBUG
    private const val TAG = "FileBark"
  }
}
