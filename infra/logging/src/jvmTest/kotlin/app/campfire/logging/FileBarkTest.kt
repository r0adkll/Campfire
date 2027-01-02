// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.Heartwood
import app.campfire.core.logging.LogPriority
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isLessThanOrEqualTo
import assertk.assertions.isTrue
import assertk.assertions.startsWith
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.datetime.TimeZone
import kotlinx.io.IOException
import kotlinx.io.files.Path

class FileBarkTest {

  private val dir: File = createTempDirectory("filebark").toFile()
  private val logFile get() = File(dir, FileBark.FILE_NAME)

  private val fixedClock = object : Clock {
    override fun now() = Instant.parse("2026-12-23T11:14:15.926Z")
  }

  @AfterTest
  fun cleanUp() {
    dir.deleteRecursively()
  }

  private fun fileBark(
    header: String? = null,
    maxFileBytes: Long = FileBark.DEFAULT_MAX_FILE_BYTES,
    maxArchives: Int = FileBark.DEFAULT_MAX_ARCHIVES,
    queueCapacity: Int = FileBark.DEFAULT_QUEUE_CAPACITY,
    directory: File = dir,
    onWriteError: (Throwable) -> Unit = {},
    dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
    clock: Clock = fixedClock,
    timeZone: () -> TimeZone = { TimeZone.of("America/Los_Angeles") },
    threadName: () -> String = { "worker" },
  ) = FileBark(
    directory = Path(directory.path),
    header = header,
    maxFileBytes = maxFileBytes,
    maxArchives = maxArchives,
    queueCapacity = queueCapacity,
    clock = clock,
    timeZone = timeZone,
    threadName = threadName,
    onWriteError = onWriteError,
    dispatcher = dispatcher,
  )

  private fun FileBark.line(message: String, tag: String = "Tag") = log(LogPriority.DEBUG, tag, null) { message }

  @Test
  fun `writes the header, then lines in order`() = runBlocking {
    val bark = fileBark(header = "Campfire 1.0 · pid 42")
    bark.line("first")
    bark.line("second")
    bark.shutdown()

    assertThat(logFile.readLines()).containsExactly(
      "=== Campfire 1.0 · pid 42 ===",
      "2026-12-23T03:14:15.926-08:00 D [worker] Tag: first",
      "2026-12-23T03:14:15.926-08:00 D [worker] Tag: second",
    )
  }

  @Test
  fun `skips lines below the minimum priority without building them`() = runBlocking {
    val bark = fileBark()
    var built = false
    bark.log(LogPriority.VERBOSE, "Store", null) {
      built = true
      "huge cache dump"
    }
    bark.line("kept")
    bark.shutdown()

    assertThat(built).isFalse()
    assertThat(logFile.readLines()).containsExactly("2026-12-23T03:14:15.926-08:00 D [worker] Tag: kept")
  }

  @Test
  fun `appends to the file a previous process left behind`() = runBlocking {
    logFile.writeText("from before\n")
    val bark = fileBark()
    bark.line("after")
    bark.shutdown()

    assertThat(logFile.readLines()).containsExactly(
      "from before",
      "2026-12-23T03:14:15.926-08:00 D [worker] Tag: after",
    )
  }

  @Test
  fun `rolls over into archives and deletes the oldest`() = runBlocking {
    val maxBytes = 300L
    val bark = fileBark(maxFileBytes = maxBytes, maxArchives = 2)
    repeat(40) { bark.line("line $it") }
    bark.shutdown()

    val names = dir.list()!!.sorted()
    assertThat(names).containsExactly("campfire.log", "campfire.log.1", "campfire.log.2")
    names.forEach { assertThat(File(dir, it).length()).isLessThanOrEqualTo(maxBytes) }

    // Oldest first, the three files hold an unbroken run ending in the newest line.
    val kept = listOf("campfire.log.2", "campfire.log.1", "campfire.log")
      .flatMap { File(dir, it).readLines() }
      .map { it.substringAfter("Tag: line ").toInt() }
    assertThat(kept).isEqualTo((kept.first()..39).toList())
    assertThat(kept.first() > 0).isTrue()
  }

  @Test
  fun `rolls over a full file left by a previous process before writing`() = runBlocking {
    logFile.writeText("x".repeat(250) + "\n")
    val bark = fileBark(maxFileBytes = 300L)
    bark.line("new")
    bark.shutdown()

    assertThat(File(dir, "campfire.log.1").readText()).startsWith("xxx")
    assertThat(logFile.readLines()).containsExactly("2026-12-23T03:14:15.926-08:00 D [worker] Tag: new")
  }

  @Test
  fun `with no archives a full file is replaced`() = runBlocking {
    val bark = fileBark(maxFileBytes = 120L, maxArchives = 0)
    repeat(5) { bark.line("line $it") }
    bark.shutdown()

    assertThat(dir.list()!!.toList()).containsExactly("campfire.log")
    assertThat(logFile.readLines().last()).isEqualTo("2026-12-23T03:14:15.926-08:00 D [worker] Tag: line 4")
  }

  @Test
  fun `keeps every line from concurrent writers, each in its own order`() = runBlocking {
    val bark = fileBark()
    val threads = (0 until 8).map { t ->
      Thread { repeat(500) { i -> bark.line("$i", tag = "T$t") } }.apply { start() }
    }
    threads.forEach { it.join() }
    bark.shutdown()

    val byThread = logFile.readLines().groupBy(
      keySelector = { it.substringAfter("] ").substringBefore(':') },
      valueTransform = { it.substringAfterLast(": ").toInt() },
    )
    assertThat(byThread.keys).isEqualTo((0 until 8).map { "T$it" }.toSet())
    byThread.values.forEach { assertThat(it).isEqualTo((0 until 500).toList()) }
  }

  @Test
  fun `counts lines dropped by a full queue and records them`() = runBlocking {
    // The writer coroutine never runs on an unadvanced test dispatcher, so the queue fills.
    val bark = fileBark(queueCapacity = 2, dispatcher = StandardTestDispatcher())
    repeat(5) { bark.line("line $it") }
    bark.drainBlocking()

    assertThat(logFile.readLines()).containsExactly(
      "2026-12-23T03:14:15.926-08:00 W [worker] FileBark: 3 log line(s) dropped: the write queue was full",
      "2026-12-23T03:14:15.926-08:00 D [worker] Tag: line 0",
      "2026-12-23T03:14:15.926-08:00 D [worker] Tag: line 1",
    )
  }

  @Test
  fun `drainBlocking writes queued lines on the calling thread`() {
    val bark = fileBark(dispatcher = StandardTestDispatcher())
    bark.line("before the crash")
    assertThat(logFile.exists()).isFalse()

    bark.drainBlocking()

    assertThat(logFile.readLines()).containsExactly("2026-12-23T03:14:15.926-08:00 D [worker] Tag: before the crash")
  }

  @Test
  fun `drainBlocking writes the header first when the writer never ran`() {
    val bark = fileBark(header = "Campfire 1.0", queueCapacity = 1, dispatcher = StandardTestDispatcher())
    bark.line("kept")
    bark.line("dropped")
    bark.drainBlocking()

    assertThat(logFile.readLines()).containsExactly(
      "=== Campfire 1.0 ===",
      "2026-12-23T03:14:15.926-08:00 W [worker] FileBark: 1 log line(s) dropped: the write queue was full",
      "2026-12-23T03:14:15.926-08:00 D [worker] Tag: kept",
    )
  }

  @Test
  fun `a line keeps the time, thread and extras it was logged with, and is formatted later`() {
    var now = fixedClock.now()
    var thread = "caller"
    var zoneReads = 0
    val extras = mutableMapOf("k" to "before")
    val bark = fileBark(
      dispatcher = StandardTestDispatcher(),
      clock = object : Clock {
        override fun now() = now
      },
      timeZone = { TimeZone.UTC.also { zoneReads++ } },
      threadName = { thread },
    )

    bark.log(LogPriority.DEBUG, "Tag", extras) { "hi" }
    assertThat(zoneReads).isEqualTo(0)
    now += 1.hours
    thread = "writer"
    extras["k"] = "after"
    bark.drainBlocking()

    assertThat(logFile.readLines()).containsExactly("2026-12-23T11:14:15.926Z D [caller] Tag: hi {k=before}")
  }

  @Test
  fun `the time zone is cached and refreshed after a minute or when the clock goes back`() {
    var now = fixedClock.now()
    var zoneReads = 0
    val bark = fileBark(
      dispatcher = StandardTestDispatcher(),
      clock = object : Clock {
        override fun now() = now
      },
      timeZone = { TimeZone.UTC.also { zoneReads++ } },
    )
    fun readsAfterLineAt(offset: Duration): Int {
      now = fixedClock.now() + offset
      bark.line("x")
      bark.drainBlocking()
      return zoneReads
    }

    assertThat(readsAfterLineAt(0.seconds)).isEqualTo(1)
    assertThat(readsAfterLineAt(59.seconds)).isEqualTo(1)
    assertThat(readsAfterLineAt(60.seconds)).isEqualTo(2)
    assertThat(readsAfterLineAt(30.seconds)).isEqualTo(3)
  }

  @Test
  fun `a failed write drops the line, reports once, and the next line retries`() = runBlocking {
    val blocked = File(dir, "logs").apply { writeText("not a directory") }
    val errors = mutableListOf<Throwable>()
    val bark = fileBark(
      directory = blocked,
      onWriteError = { errors += it },
      dispatcher = StandardTestDispatcher(),
    )

    bark.line("lost 1")
    bark.line("lost 2")
    bark.drainBlocking()
    assertThat(errors.size).isEqualTo(1)
    assertThat(errors.single()).isInstanceOf<IOException>()

    blocked.delete()
    bark.line("kept")
    bark.drainBlocking()

    assertThat(File(blocked, FileBark.FILE_NAME).readLines())
      .containsExactly("2026-12-23T03:14:15.926-08:00 D [worker] Tag: kept")
  }

  @Test
  fun `a throwing message does not reach the caller`() = runBlocking {
    val bark = fileBark()
    bark.log(LogPriority.ERROR, "Tag", null) { error("boom") }
    bark.line("still logging")
    bark.shutdown()

    assertThat(logFile.readText()).doesNotContain("boom")
    assertThat(logFile.readLines()).containsExactly("2026-12-23T03:14:15.926-08:00 D [worker] Tag: still logging")
  }

  @Test
  fun `flush waits for every line logged before it`() = runBlocking {
    val bark = fileBark()

    repeat(200) { round ->
      bark.line("line $round")
      bark.flush()

      assertThat(logFile.readLines().last()).isEqualTo("2026-12-23T03:14:15.926-08:00 D [worker] Tag: line $round")
    }
    bark.shutdown()
  }

  @Test
  fun `flush returns once a failed line is given up on`() = runBlocking {
    // A file where the directory should be: every write fails.
    val blocked = File(dir, "blocked").apply { writeText("") }
    val bark = fileBark(directory = blocked)

    bark.line("lost")
    bark.flush()

    bark.shutdown()
  }

  @Test
  fun `the crash drain logs the crash, writes it out, then calls the previous handler`() {
    val original = Thread.getDefaultUncaughtExceptionHandler()
    val handedOff = mutableListOf<Throwable>()
    Thread.setDefaultUncaughtExceptionHandler { _, e -> handedOff += e }
    val bark = fileBark(dispatcher = StandardTestDispatcher())
    Heartwood.grow(bark)
    try {
      bark.installCrashDrain()
      val crash = IllegalStateException("kaboom")

      Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), crash)

      val text = logFile.readText()
      assertThat(text).startsWith("2026-12-23T03:14:15.926-08:00 E [worker] Crash: Uncaught exception on thread")
      assertThat(text.contains("  java.lang.IllegalStateException: kaboom")).isTrue()
      assertThat(handedOff).containsExactly(crash)
    } finally {
      Heartwood.shrink(bark)
      Thread.setDefaultUncaughtExceptionHandler(original)
    }
  }
}
