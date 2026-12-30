// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl

import android.content.ContextWrapper
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import java.lang.reflect.Proxy
import kotlin.test.Test

@UnstableApi
class AudioOffloadControllerTest {

  private val player = FakeExoPlayer()
  private val controller = AudioOffloadController(ContextWrapper(null), player.exoPlayer)

  @Test
  fun `offloads at 1x and faster`() {
    assertThat(player.offloadEnabled).isTrue()

    player.setSpeed(1.25f)

    assertThat(player.offloadEnabled).isTrue()
    assertThat(controller.diagnostics.value.speedPreventsOffload).isFalse()
  }

  @Test
  fun `stops offloading below 1x and resumes at 1x`() {
    player.setSpeed(0.9f)

    assertThat(player.offloadEnabled).isFalse()
    assertThat(controller.diagnostics.value.speedPreventsOffload).isTrue()

    player.setSpeed(1f)

    assertThat(player.offloadEnabled).isTrue()
    assertThat(controller.diagnostics.value.speedPreventsOffload).isFalse()
  }

  @Test
  fun `slowing down while offloaded flushes with one seek in place`() {
    player.startTrack(offload = true)

    player.setSpeed(0.9f)
    player.setSpeed(0.8f)

    assertThat(player.seeks).containsExactly(2 to 5_000L)
  }

  @Test
  fun `slowing down while decoding doesn't seek`() {
    player.startTrack(offload = false)

    player.setSpeed(0.9f)

    assertThat(player.seeks).isEmpty()
  }

  @Test
  fun `slowing down after playback ended doesn't seek`() {
    player.startTrack(offload = true)
    player.playbackState = Player.STATE_ENDED

    player.setSpeed(0.9f)

    assertThat(player.offloadEnabled).isFalse()
    assertThat(player.seeks).isEmpty()
  }

  @Test
  fun `allowing slow speeds offloads below 1x`() {
    player.setSpeed(0.9f)

    controller.setSlowSpeedsAllowed(true)

    assertThat(player.offloadEnabled).isTrue()
    assertThat(controller.diagnostics.value.speedPreventsOffload).isFalse()

    controller.setSlowSpeedsAllowed(false)

    assertThat(player.offloadEnabled).isFalse()
  }

  @Test
  fun `allowing slow speeds doesn't override the setting or the equalizer`() {
    controller.setSlowSpeedsAllowed(true)
    player.setSpeed(0.9f)

    controller.setSettingEnabled(false)
    assertThat(player.offloadEnabled).isFalse()

    controller.setSettingEnabled(true)
    controller.setEqualizerEnabled(true)
    assertThat(player.offloadEnabled).isFalse()
  }
}

/** The parts of [ExoPlayer] the controller uses, at 5s into the third item. */
@UnstableApi
private class FakeExoPlayer {

  var playbackState = Player.STATE_READY
  val seeks = mutableListOf<Pair<Int, Long>>()
  val offloadEnabled: Boolean
    get() = trackSelection.audioOffloadPreferences.audioOffloadMode == AUDIO_OFFLOAD_MODE_ENABLED

  private var trackSelection = TrackSelectionParameters.DEFAULT
  private var playbackParameters = PlaybackParameters.DEFAULT
  private val listeners = mutableListOf<Player.Listener>()
  private val analyticsListeners = mutableListOf<AnalyticsListener>()

  val exoPlayer: ExoPlayer = Proxy.newProxyInstance(
    ExoPlayer::class.java.classLoader,
    arrayOf(ExoPlayer::class.java),
  ) { _, method, args ->
    when (method.name) {
      "addListener" -> listeners += args[0] as Player.Listener
      "addAnalyticsListener" -> analyticsListeners += args[0] as AnalyticsListener
      "getTrackSelectionParameters" -> return@newProxyInstance trackSelection
      "setTrackSelectionParameters" -> trackSelection = args[0] as TrackSelectionParameters
      "getPlaybackParameters" -> return@newProxyInstance playbackParameters
      "getPlaybackState" -> return@newProxyInstance playbackState
      "getCurrentMediaItemIndex" -> return@newProxyInstance 2
      "getCurrentPosition" -> return@newProxyInstance 5_000L
      "seekTo" -> seeks += args[0] as Int to args[1] as Long
      else -> error("Unexpected call to ${method.name}")
    }
    null
  } as ExoPlayer

  fun setSpeed(speed: Float) {
    playbackParameters = PlaybackParameters(speed)
    listeners.forEach { it.onPlaybackParametersChanged(playbackParameters) }
  }

  fun startTrack(offload: Boolean) {
    val eventTime = AnalyticsListener.EventTime(0L, Timeline.EMPTY, 0, null, 0L, Timeline.EMPTY, 0, null, 0L, 0L)
    val config = AudioSink.AudioTrackConfig(C.ENCODING_AAC_LC, 44_100, 12, false, offload, 1_024)
    analyticsListeners.forEach { it.onAudioTrackInitialized(eventTime, config) }
  }
}
