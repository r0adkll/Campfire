// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioOffloadSupportProvider
import app.campfire.audioplayer.model.AudioOutputDiagnostics
import app.campfire.core.logging.bark
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Lets the device's audio hardware decode and play supported audio ("offload"), so the CPU can sleep
 * while a book plays instead of decoding it.
 *
 * Offload is only used where the hardware can also change playback speed and play gapless, so
 * neither stops working, and never while the equalizer is on: its effects work on decoded audio,
 * so they can't process an offloaded stream. Nor below 1x speed, where offloaded playback can get
 * stuck flipping between playing and buffering (androidx/media#3656); [setSlowSpeedsAllowed] lifts
 * that to test fixes for it.
 *
 * Switching to decoded audio mid-playback needs care. Effects created on an offloaded session fail,
 * and the decoded output that replaces it can stall (Media3 then reports the player stuck). So when
 * leaving offload this flushes the pipeline with a seek in place, and the equalizer's effects wait,
 * via [runWhenDecoded], until a decoded output is playing.
 */
@OptIn(UnstableApi::class)
internal class AudioOffloadController(
  context: Context,
  private val exoPlayer: ExoPlayer,
) {

  private val supportProvider = DefaultAudioOffloadSupportProvider(context)

  private val _diagnostics = MutableStateFlow(
    AudioOutputDiagnostics(
      offloaded = null,
      format = null,
      sampleRate = null,
      channelCount = null,
      offloadSettingEnabled = true,
      equalizerEnabled = false,
      speedPreventsOffload = false,
      hardwareSupport = null,
    ),
  )

  /** What's being played and how, for the developer screen. */
  val diagnostics: StateFlow<AudioOutputDiagnostics> = _diagnostics.asStateFlow()

  private var settingEnabled = true
  private var equalizerEnabled = false
  private var slowSpeedsAllowed = false

  /** The audio track the player is playing to, if any. */
  private var audioTrack: AudioSink.AudioTrackConfig? = null
  private var pendingUntilDecoded: (() -> Unit)? = null

  init {
    exoPlayer.addListener(
      object : Player.Listener {
        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
          applyPreferences()
        }
      },
    )
    exoPlayer.addAnalyticsListener(
      object : AnalyticsListener {
        override fun onAudioTrackInitialized(
          eventTime: AnalyticsListener.EventTime,
          audioTrackConfig: AudioSink.AudioTrackConfig,
        ) {
          audioTrack = audioTrackConfig
          _diagnostics.update { it.copy(offloaded = audioTrackConfig.offload) }
          bark {
            "Audio track initialized (offload=${audioTrackConfig.offload}, speed=${exoPlayer.playbackParameters.speed})"
          }
          if (!audioTrackConfig.offload) {
            pendingUntilDecoded?.let { block ->
              pendingUntilDecoded = null
              block()
            }
          }
        }

        override fun onAudioTrackReleased(
          eventTime: AnalyticsListener.EventTime,
          audioTrackConfig: AudioSink.AudioTrackConfig,
        ) {
          // A replacement can be initialized before the old track is released
          if (audioTrack == audioTrackConfig) {
            audioTrack = null
            _diagnostics.update { it.copy(offloaded = null) }
          }
        }

        override fun onAudioInputFormatChanged(
          eventTime: AnalyticsListener.EventTime,
          format: Format,
          decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
          val support = supportProvider.getAudioOffloadSupport(format, exoPlayer.audioAttributes)
          _diagnostics.update {
            it.copy(
              format = listOfNotNull(format.sampleMimeType, format.codecs?.let { codecs -> "($codecs)" })
                .joinToString(" ")
                .ifEmpty { null },
              sampleRate = format.sampleRate.takeIf { rate -> rate != Format.NO_VALUE },
              channelCount = format.channelCount.takeIf { count -> count != Format.NO_VALUE },
              hardwareSupport = AudioOutputDiagnostics.HardwareSupport(
                format = support.isFormatSupported,
                speedChange = support.isSpeedChangeSupported,
                gapless = support.isGaplessSupported,
              ),
            )
          }
        }
      },
    )
    applyPreferences()
  }

  private val isPlayingOffloaded: Boolean get() = audioTrack?.offload == true

  fun setSettingEnabled(enabled: Boolean) {
    settingEnabled = enabled
    applyPreferences()
  }

  fun setEqualizerEnabled(enabled: Boolean) {
    equalizerEnabled = enabled
    applyPreferences()
  }

  /** Whether to offload below 1x speed too, despite the stalls. */
  fun setSlowSpeedsAllowed(allowed: Boolean) {
    slowSpeedsAllowed = allowed
    applyPreferences()
  }

  /**
   * Runs [block] now if the audio is decoded here (or nothing is playing), otherwise once the
   * offloaded output has been replaced by a decoded one. Only the latest block is kept.
   */
  fun runWhenDecoded(block: () -> Unit) {
    if (isPlayingOffloaded) {
      pendingUntilDecoded = block
    } else {
      pendingUntilDecoded = null
      block()
    }
  }

  private fun applyPreferences() {
    val speedPreventsOffload = exoPlayer.playbackParameters.speed < 1f && !slowSpeedsAllowed
    _diagnostics.update {
      it.copy(
        offloadSettingEnabled = settingEnabled,
        equalizerEnabled = equalizerEnabled,
        speedPreventsOffload = speedPreventsOffload,
      )
    }
    val preferences = audioOffloadPreferences(enabled = settingEnabled && !equalizerEnabled && !speedPreventsOffload)
    val current = exoPlayer.trackSelectionParameters
    if (current.audioOffloadPreferences == preferences) return

    exoPlayer.trackSelectionParameters = current.buildUpon()
      .setAudioOffloadPreferences(preferences)
      .build()

    val leavingOffload = preferences.audioOffloadMode == AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
    // Seeking once playback has ended would end it, and finish the book, a second time
    val canFlush = exoPlayer.playbackState != Player.STATE_IDLE && exoPlayer.playbackState != Player.STATE_ENDED
    if (leavingOffload && isPlayingOffloaded && canFlush) {
      // A seek in place flushes the renderer and audio sink, so the decoded output starts clean
      // instead of stalling behind the offloaded track it replaces
      exoPlayer.seekTo(exoPlayer.currentMediaItemIndex, exoPlayer.currentPosition)
    }
  }

  companion object {

    /** Offload where the hardware can keep speed changes and gapless playback working. */
    fun audioOffloadPreferences(enabled: Boolean): AudioOffloadPreferences = if (enabled) {
      AudioOffloadPreferences.Builder()
        .setAudioOffloadMode(AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED)
        .setIsSpeedChangeSupportRequired(true)
        .setIsGaplessSupportRequired(true)
        .build()
    } else {
      AudioOffloadPreferences.DEFAULT
    }
  }
}
