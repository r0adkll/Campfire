// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.Heartwood
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.writeString

/**
 * The app's log file as something the user switches on and off. While on, a [FileBark] collects
 * into [directory]; while off, nothing is registered with [Heartwood] and no line is even built.
 *
 * The choice is kept as a marker file beside the logs rather than as a setting, for two reasons.
 * It has to be readable before the dependency graph exists, because the lines worth having start
 * there: the graph being built, and the session being restored ahead of every app initializer.
 * And it has to stay on this device: settings travel in a backup, and a restore should not start
 * collecting logs on a phone whose owner never asked for them.
 *
 * With [alwaysOn] (debug builds) the file collects regardless and the choice is ignored.
 */
class FileLogging(
  private val directory: Path,
  val alwaysOn: Boolean = false,
  private val header: () -> String? = { null },
  private val onWriteError: (Throwable) -> Unit = {},
  private val createBark: (header: String?) -> FileBark = { FileBark(directory, it, onWriteError = onWriteError) },
) {

  private val marker = Path(directory, MARKER_NAME)

  // Turning on, turning off and clearing are serialized; the bark itself is swapped under [lock]
  // so restore() and flush() need no coroutine.
  private val mutex = Mutex()
  private val lock = SynchronizedObject()

  @Volatile
  private var bark: FileBark? = null

  private val _enabled = MutableStateFlow(alwaysOn)

  /** Whether logs are being collected: the user's choice, or always true with [alwaysOn]. */
  val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

  /**
   * Picks up where the last run left off: starts collecting if the user had turned logging on
   * (or [alwaysOn]). Call once, as early in the process as possible.
   */
  fun restore() {
    val on = alwaysOn || try {
      SystemFileSystem.exists(marker)
    } catch (_: Exception) {
      false
    }
    if (on) start()
    _enabled.value = on
  }

  /** Starts or stops collecting, and remembers the choice for the next run. Logs already written stay. */
  suspend fun setEnabled(enabled: Boolean) {
    if (alwaysOn) return
    mutex.withLock {
      if (enabled) {
        remember()
        start()
      } else {
        forget()
        stop()
      }
      _enabled.value = enabled
    }
  }

  /**
   * Suspends until every line logged so far is in the file, or [FLUSH_TIMEOUT] passes: whoever
   * is about to read the logs would rather miss the last lines than wait forever.
   */
  suspend fun flush() {
    val collecting = bark ?: return
    withTimeoutOrNull(FLUSH_TIMEOUT) { collecting.flush() }
  }

  /**
   * Writes out what is still queued, on the calling thread and without waiting. For the crash
   * handler: the process is about to die and nothing can suspend.
   */
  fun drainBlocking() {
    bark?.drainBlocking()
  }

  /** Whether a line has been queued that is not in the file yet. */
  val hasPendingLines: Boolean get() = bark?.hasPendingLines ?: false

  /** The log files on disk, oldest first, whether or not logging is on. */
  fun files(): List<Path> = try {
    FileBark.files(directory)
  } catch (_: Exception) {
    emptyList()
  }

  /** How much the log files take up, in bytes. */
  fun sizeBytes(): Long = files().sumOf { SystemFileSystem.metadataOrNull(it)?.size ?: 0L }

  /** Deletes every log file. Collection carries on into a fresh file if it was on. */
  suspend fun clear() = mutex.withLock {
    val wasCollecting = stop()
    files().forEach {
      try {
        SystemFileSystem.delete(it, mustExist = false)
      } catch (e: Exception) {
        onWriteError(e)
      }
    }
    if (wasCollecting) start()
  }

  private fun start() = synchronized(lock) {
    if (bark != null) return@synchronized
    val created = createBark(header())
    bark = created
    Heartwood.grow(created)
  }

  private suspend fun stop(): Boolean {
    val collecting = synchronized(lock) { bark.also { bark = null } } ?: return false
    Heartwood.shrink(collecting)
    collecting.shutdown()
    return true
  }

  private fun remember() {
    try {
      SystemFileSystem.createDirectories(directory)
      SystemFileSystem.sink(marker).buffered().use { it.writeString("") }
    } catch (e: Exception) {
      // Logging still runs for this session; it just won't come back on its own.
      onWriteError(e)
    }
  }

  private fun forget() {
    try {
      SystemFileSystem.delete(marker, mustExist = false)
    } catch (e: Exception) {
      onWriteError(e)
    }
  }

  companion object {
    const val MARKER_NAME = "enabled"
    private val FLUSH_TIMEOUT = 5.seconds
  }
}
