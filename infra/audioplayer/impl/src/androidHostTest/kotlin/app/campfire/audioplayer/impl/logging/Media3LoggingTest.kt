// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl.logging

import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import app.campfire.core.app.ApplicationInfo
import app.campfire.core.app.Flavor
import app.campfire.core.logging.Extras
import app.campfire.core.logging.Heartwood
import app.campfire.core.logging.LogPriority
import app.campfire.diagnostics.api.DiagnosticLogs
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import java.net.UnknownHostException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking

@UnstableApi
class Media3LoggingTest {

  private data class Line(val priority: LogPriority, val tag: String?, val message: String)

  private val lines = mutableListOf<Line>()
  private val recorder = object : Heartwood.Bark {
    override fun log(priority: LogPriority, tag: String?, extras: Extras?, message: () -> String) {
      lines += Line(priority, tag, message())
    }
  }

  @BeforeTest
  fun setUp() {
    Heartwood.grow(recorder)
  }

  @AfterTest
  fun tearDown() {
    Heartwood.shrink(recorder)
    Log.setLogger(Log.Logger.DEFAULT)
  }

  private val media3Own = mutableListOf<String>()
  private val logsEnabled = MutableStateFlow(false)
  private val diagnosticLogs = object : DiagnosticLogs {
    override val isSupported = true
    override val alwaysOn = false
    override val redacted = true
    override val maxSizeBytes = 0L
    override val enabled: StateFlow<Boolean> = logsEnabled
    override suspend fun setEnabled(enabled: Boolean) = Unit
    override suspend fun sizeBytes() = 0L
    override suspend fun delete() = Unit
  }

  private fun initializer(
    debugBuild: Boolean,
    scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined),
  ) = Media3LoggingInitializer(
    applicationInfo = ApplicationInfo(
      packageName = "app.campfire.android",
      debugBuild = debugBuild,
      flavor = Flavor.Standard,
      versionName = "1.0",
      versionCode = 1,
      osName = "Android",
      osVersion = "36",
    ),
    diagnosticLogs = diagnosticLogs,
    applicationScope = scope,
  ).apply {
    // Media3's default logger needs the real android.util.Log, which host tests stub out.
    media3Logger = object : Log.Logger {
      override fun d(tag: String, message: String, throwable: Throwable?) = Unit
      override fun i(tag: String, message: String, throwable: Throwable?) = Unit
      override fun w(tag: String, message: String, throwable: Throwable?) {
        media3Own += message
      }
      override fun e(tag: String, message: String, throwable: Throwable?) = Unit
    }
  }

  @Test
  fun `debug builds send Media3 logs through Heartwood with Media3's tag and level`() = runBlocking {
    initializer(debugBuild = true).onInitialize()

    Log.d("ExoPlayerImpl", "Init")
    Log.i("MediaCodecInfo", "NoSupport")
    Log.w("AudioTrackPositionTracker", "Spurious audio timestamp (system clock mismatch)")
    Log.e("ExoPlayerImplInternal", "Playback error")

    assertThat(lines).containsExactly(
      Line(LogPriority.DEBUG, "ExoPlayerImpl", "Init"),
      Line(LogPriority.INFO, "MediaCodecInfo", "NoSupport"),
      Line(LogPriority.WARN, "AudioTrackPositionTracker", "Spurious audio timestamp (system clock mismatch)"),
      Line(LogPriority.ERROR, "ExoPlayerImplInternal", "Playback error"),
    )
  }

  @Test
  fun `a throwable is appended the way Media3 formats it`() = runBlocking {
    initializer(debugBuild = true).onInitialize()

    // Media3 shortens a no-network failure to one line (the stack-trace path needs the real
    // android.util.Log, which host tests stub out).
    Log.e("ExoPlayerImplInternal", "Playback error", UnknownHostException("abs.example.com"))

    assertThat(lines).containsExactly(
      Line(LogPriority.ERROR, "ExoPlayerImplInternal", "Playback error\n  UnknownHostException (no network)\n"),
    )
  }

  @Test
  fun `release builds keep Media3 out of Heartwood while diagnostic logs are off`() = runBlocking {
    initializer(debugBuild = false).onInitialize()

    Log.w("AudioTrackPositionTracker", "Spurious audio timestamp")

    assertThat(media3Own).containsExactly("Spurious audio timestamp")
    assertThat(lines).isEmpty()
  }

  @Test
  fun `release builds send Media3 logs through Heartwood while diagnostic logs are on`() = runBlocking {
    logsEnabled.value = true
    initializer(debugBuild = false).onInitialize()

    Log.w("AudioTrackPositionTracker", "Spurious audio timestamp")

    assertThat(lines).containsExactly(
      Line(LogPriority.WARN, "AudioTrackPositionTracker", "Spurious audio timestamp"),
    )
  }

  @Test
  fun `release builds follow diagnostic logs being switched on and off`() = runBlocking {
    initializer(debugBuild = false).onInitialize()

    logsEnabled.value = true
    Log.w("AudioTrackPositionTracker", "while on")
    logsEnabled.value = false
    Log.w("AudioTrackPositionTracker", "after off")

    assertThat(lines).containsExactly(Line(LogPriority.WARN, "AudioTrackPositionTracker", "while on"))
    assertThat(media3Own).containsExactly("after off")
  }
}
