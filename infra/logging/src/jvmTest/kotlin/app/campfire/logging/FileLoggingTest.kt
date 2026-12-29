// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.bark
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThan
import assertk.assertions.isTrue
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path

class FileLoggingTest {

  private val dir: File = createTempDirectory("filelogging").toFile()
  private val logFile get() = File(dir, FileBark.FILE_NAME)
  private val started = mutableListOf<FileLogging>()

  @AfterTest
  fun cleanUp() {
    // Leaves nothing registered with Heartwood for the next test.
    runBlocking { started.forEach { it.setEnabled(false) } }
    dir.deleteRecursively()
  }

  private fun logging(alwaysOn: Boolean = false, header: String? = null) =
    FileLogging(Path(dir.path), alwaysOn = alwaysOn, header = { header }).also { started += it }

  /** The messages in the log file, without the timestamp, thread and tag. */
  private fun messages() = logFile.readLines().map { it.substringAfter("Test: ", it) }

  private fun line(message: String) = bark("Test") { message }

  @Test
  fun `collects nothing until it is turned on`() = runBlocking {
    val logging = logging()
    logging.restore()
    var built = false

    bark("Test") {
      built = true
      "before"
    }

    assertThat(logging.enabled.value).isFalse()
    assertThat(built).isFalse()
    assertThat(dir.list()!!.toList()).isEmpty()
  }

  @Test
  fun `collects while on and stops when turned off`() = runBlocking {
    val logging = logging()
    logging.restore()

    logging.setEnabled(true)
    line("while on")
    logging.setEnabled(false)
    line("after off")

    assertThat(logging.enabled.value).isFalse()
    assertThat(messages()).containsExactly("while on")
  }

  @Test
  fun `the choice carries over to the next run`() = runBlocking {
    logging().apply {
      restore()
      setEnabled(true)
      line("first run")
      // The process ends without turning logging off.
      flush()
    }

    val nextRun = FileLogging(Path(dir.path)).also { started += it }
    nextRun.restore()
    line("second run")
    nextRun.flush()

    assertThat(nextRun.enabled.value).isTrue()
    // Both runs' barks are still registered here, so the first run's line is not asserted on.
    assertThat(messages().last()).isEqualTo("second run")
  }

  @Test
  fun `turning it off carries over too`() = runBlocking {
    logging().apply {
      restore()
      setEnabled(true)
      setEnabled(false)
    }

    val nextRun = logging()
    nextRun.restore()
    line("second run")

    assertThat(nextRun.enabled.value).isFalse()
    assertThat(logFile.exists()).isFalse()
  }

  @Test
  fun `always on collects without being asked and cannot be turned off`() = runBlocking {
    val logging = logging(alwaysOn = true)
    logging.restore()

    logging.setEnabled(false)
    line("still collected")
    logging.flush()

    assertThat(logging.enabled.value).isTrue()
    assertThat(messages()).containsExactly("still collected")
    assertThat(File(dir, FileLogging.MARKER_NAME).exists()).isFalse()
  }

  @Test
  fun `each start writes the header again`() = runBlocking {
    val logging = logging(header = "Campfire 1.0")
    logging.restore()

    logging.setEnabled(true)
    logging.setEnabled(false)
    logging.setEnabled(true)
    logging.setEnabled(false)

    assertThat(logFile.readLines()).containsExactly("=== Campfire 1.0 ===", "=== Campfire 1.0 ===")
  }

  @Test
  fun `flush writes the queued lines without stopping`() = runBlocking {
    val logging = logging()
    logging.setEnabled(true)

    line("one")
    logging.flush()
    assertThat(messages()).containsExactly("one")

    line("two")
    logging.flush()
    assertThat(messages()).containsExactly("one", "two")
  }

  @Test
  fun `lists the files oldest first and sums their size`() = runBlocking {
    val logging = logging()
    File(dir, "campfire.log").writeText("newest")
    File(dir, "campfire.log.1").writeText("older")
    File(dir, "campfire.log.2").writeText("oldest")
    File(dir, FileLogging.MARKER_NAME).writeText("")

    assertThat(logging.files().map { it.name }).containsExactly("campfire.log.2", "campfire.log.1", "campfire.log")
    assertThat(logging.sizeBytes()).isEqualTo(17L)
  }

  @Test
  fun `clearing deletes the logs and keeps collecting`() = runBlocking {
    val logging = logging()
    logging.setEnabled(true)
    File(dir, "campfire.log.1").writeText("older")
    line("before")
    logging.flush()
    assertThat(logging.sizeBytes()).isGreaterThan(0L)

    logging.clear()
    assertThat(logging.sizeBytes()).isEqualTo(0L)

    line("after")
    logging.flush()
    assertThat(logging.enabled.value).isTrue()
    assertThat(messages()).containsExactly("after")
    assertThat(File(dir, "campfire.log.1").exists()).isFalse()
  }

  @Test
  fun `clearing while off leaves it off`() = runBlocking {
    val logging = logging()
    logFile.writeText("left over\n")

    logging.clear()
    line("ignored")

    assertThat(logging.enabled.value).isFalse()
    assertThat(logFile.exists()).isFalse()
  }

  @Test
  fun `the crash drain writes out whichever file is collecting`() = runBlocking {
    val original = Thread.getDefaultUncaughtExceptionHandler()
    val handedOff = mutableListOf<Throwable>()
    Thread.setDefaultUncaughtExceptionHandler { _, e -> handedOff += e }
    val logging = logging()
    try {
      logging.installCrashDrain()
      val handler = Thread.getDefaultUncaughtExceptionHandler()!!

      // Off: nothing to write, and the crash still reaches the previous handler.
      handler.uncaughtException(Thread.currentThread(), IllegalStateException("while off"))
      assertThat(logFile.exists()).isFalse()

      logging.setEnabled(true)
      handler.uncaughtException(Thread.currentThread(), IllegalStateException("while on"))

      assertThat(logFile.readText().contains("java.lang.IllegalStateException: while on")).isTrue()
      assertThat(handedOff.map { it.message }).containsExactly("while off", "while on")
    } finally {
      Thread.setDefaultUncaughtExceptionHandler(original)
    }
  }
}
