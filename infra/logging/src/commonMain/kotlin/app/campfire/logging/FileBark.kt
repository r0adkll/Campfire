// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.Extras
import app.campfire.core.logging.Heartwood
import app.campfire.core.logging.LogPriority
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.io.Buffer
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.writeString

/**
 * A [Heartwood.Bark] that appends every log line to `campfire.log` in [directory], so logs
 * survive the logcat ring buffer being flooded by other apps.
 *
 * Callers only evaluate their message, note the time and thread, and hand both to a bounded queue;
 * a single writer coroutine formats and appends the line, and flushes whenever the queue runs dry.
 * When the queue is full the line is dropped and counted, and the writer records how many were
 * lost. The file rolls over at [maxFileBytes] into `campfire.log.1` … `campfire.log.N`
 * ([maxArchives]), oldest deleted. Lines below [minPriority] are skipped: VERBOSE carries Store
 * cache dumps that can run to tens of kilobytes a line and would roll a night of logs away in
 * under half an hour.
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

  private val currentFile = Path(directory, FILE_NAME)
  private val queue = Channel<Entry>(queueCapacity)
  private val dropped = AtomicInt(0)

  // How many lines have been queued and how many of those the writer is done with, so flush()
  // can wait for the lines logged before it, including one the writer has taken off the queue
  // but not written yet.
  private val queued = AtomicLong(0)
  private val written = MutableStateFlow(0L)

  // Guards everything below: the writer coroutine and drainBlocking() both write under it.
  private val lock = SynchronizedObject()
  private var sink: Sink? = null
  private var size = 0L
  private var errorReported = false
  private var pendingHeader = header
  private val lineBuffer = Buffer()
  private var cachedZone: TimeZone? = null
  private var zoneReadAt = Instant.DISTANT_PAST

  private val scope = CoroutineScope(SupervisorJob() + dispatcher)

  private val writer: Job

  init {
    writer = scope.launch {
      synchronized(lock) {
        writeHeaderLocked()
        flushLocked()
      }
      for (entry in queue) {
        synchronized(lock) {
          writeLocked(entry)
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
      // Extras are copied because the writer reads them later, on another thread.
      val entry = Entry(clock.now(), priority, threadName(), tag, extras?.toMap(), message())
      if (queue.trySend(entry).isSuccess) queued.incrementAndFetch() else dropped.incrementAndFetch()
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
      writeHeaderLocked()
      drainLocked()
      flushLocked()
    }
  }

  /** Whether a line has been queued that the writer is not done with yet. */
  val hasPendingLines: Boolean get() = written.value < queued.load()

  /**
   * Suspends until every line logged before this call is in the file. Unlike [drainBlocking],
   * this also waits for a line the writer has already taken off the queue, so use it wherever
   * the file is about to be read.
   */
  suspend fun flush() {
    val target = queued.load()
    written.first { it >= target }
    synchronized(lock) { flushLocked() }
  }

  /** Stops accepting lines, writes the ones already queued, and closes the file. */
  suspend fun shutdown() {
    queue.close()
    writer.join()
    scope.cancel()
  }

  private fun drainLocked() {
    while (true) {
      val entry = queue.tryReceive().getOrNull() ?: break
      writeLocked(entry)
    }
  }

  private fun writeHeaderLocked() {
    val header = pendingHeader ?: return
    pendingHeader = null
    appendLocked { "=== $header ===\n" }
  }

  private fun writeLocked(entry: Entry) {
    val lost = dropped.exchange(0)
    if (lost > 0) {
      appendLocked {
        Entry(
          instant = clock.now(),
          priority = LogPriority.WARN,
          thread = threadName(),
          tag = TAG,
          extras = null,
          message = "$lost log line(s) dropped: the write queue was full",
        ).format()
      }
    }
    appendLocked { entry.format() }
    // Counted whether or not the write succeeded: a failed line is dropped, not retried.
    written.value++
  }

  private fun Entry.format() = formatLine(instant, zoneLocked(instant), priority, thread, tag, extras, message)

  /**
   * The system zone, re-read once a line is [ZONE_REFRESH] past the last read (or before it, if
   * the clock was set back). Every line prints its offset, so a briefly stale zone still gives
   * the right instant.
   */
  private fun zoneLocked(instant: Instant): TimeZone {
    val cached = cachedZone
    if (cached != null && instant >= zoneReadAt && instant - zoneReadAt < ZONE_REFRESH) return cached
    return timeZone().also {
      cachedZone = it
      zoneReadAt = instant
    }
  }

  private inline fun appendLocked(text: () -> String) {
    try {
      lineBuffer.writeString(text())
      val bytes = lineBuffer.size
      sinkForLocked(bytes).write(lineBuffer, bytes)
      size += bytes
    } catch (e: Exception) {
      lineBuffer.clear()
      failLocked(e)
    }
  }

  private fun sinkForLocked(incoming: Long): Sink {
    if (sink == null) {
      SystemFileSystem.createDirectories(directory)
      size = SystemFileSystem.metadataOrNull(currentFile)?.size ?: 0L
    }
    if (size > 0 && size + incoming > maxFileBytes) {
      rotateLocked()
    }
    return sink ?: SystemFileSystem.sink(currentFile, append = true).buffered().also { sink = it }
  }

  private fun rotateLocked() {
    closeSinkLocked()
    SystemFileSystem.delete(archive(maxArchives), mustExist = false)
    for (index in maxArchives - 1 downTo 1) {
      val from = archive(index)
      if (SystemFileSystem.exists(from)) SystemFileSystem.atomicMove(from, archive(index + 1))
    }
    if (maxArchives > 0) {
      SystemFileSystem.atomicMove(currentFile, archive(1))
    } else {
      SystemFileSystem.delete(currentFile, mustExist = false)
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

  /** What has to be captured on the logging thread; the writer turns it into text. */
  private class Entry(
    val instant: Instant,
    val priority: LogPriority,
    val thread: String,
    val tag: String?,
    val extras: Extras?,
    val message: String,
  )

  companion object {
    const val FILE_NAME = "campfire.log"
    const val DEFAULT_MAX_FILE_BYTES = 5L * 1024 * 1024
    const val DEFAULT_MAX_ARCHIVES = 2
    const val DEFAULT_QUEUE_CAPACITY = 10_000
    val DEFAULT_MIN_PRIORITY = LogPriority.DEBUG
    private const val TAG = "FileBark"

    /** The log files that exist in [directory], oldest first. */
    fun files(directory: Path, maxArchives: Int = DEFAULT_MAX_ARCHIVES): List<Path> =
      ((maxArchives downTo 1).map { Path(directory, "$FILE_NAME.$it") } + Path(directory, FILE_NAME))
        .filter { SystemFileSystem.exists(it) }
    private val ZONE_REFRESH = 1.minutes
  }
}
