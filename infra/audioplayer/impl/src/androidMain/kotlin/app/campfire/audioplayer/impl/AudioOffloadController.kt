// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioOffloadSupportProvider
import app.campfire.audioplayer.model.AudioOutputDiagnostics
import app.campfire.core.logging.LogPriority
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
 * so they can't process an offloaded stream.
 *
 * Switching to decoded audio mid-playback needs care. Effects created on an offloaded session fail,
 * and the decoded output that replaces it can stall (Media3 then reports the player stuck). So when
 * leaving offload this flushes the pipeline with a seek in place, and the equalizer's effects wait,
 * via [runWhenDecoded], until a decoded output is playing.
 *
 * Offloaded playback can also get stuck flipping between playing and buffering at one position
 * (see [OffloadStallDetector]). The same flush is tried first, but it doesn't always clear it, so if
 * the loop comes back soon after, offload is given up until another book is played.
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
      hardwareSupport = null,
    ),
  )

  /** What's being played and how, for the developer screen. */
  val diagnostics: StateFlow<AudioOutputDiagnostics> = _diagnostics.asStateFlow()

  private var settingEnabled = true
  private var equalizerEnabled = false
  private var stalledBook = false
  private var bookId: String? = null
  private val stallDetector = OffloadStallDetector()

  /** The audio track the player is playing to, if any. */
  private var audioTrack: AudioSink.AudioTrackConfig? = null
  private var pendingUntilDecoded: (() -> Unit)? = null

  // Read from the playback thread by the load control
  @Volatile private var offloaded = false

  @Volatile private var inputBitrate = Format.NO_VALUE

  /**
   * The offloaded audio's bitrate in bits per second, zero or less if it isn't known, or null
   * when the audio isn't offloaded.
   */
  val offloadedBitrate: Int? get() = if (offloaded) inputBitrate else null

  init {
    exoPlayer.addListener(
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_BUFFERING && exoPlayer.playWhenReady && isPlayingOffloaded) {
            onOffloadedBuffering()
          }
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
          offloaded = audioTrackConfig.offload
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
            offloaded = false
            _diagnostics.update { it.copy(offloaded = null) }
          }
        }

        override fun onAudioInputFormatChanged(
          eventTime: AnalyticsListener.EventTime,
          format: Format,
          decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
          inputBitrate = format.bitrate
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

  /**
   * Called as each session is prepared. Offload given up after repeated stalls comes back for a
   * different book, but not when the same one is prepared again (e.g. to recover from an error).
   */
  fun onBookPrepared(libraryItemId: String) {
    if (libraryItemId == bookId) return
    bookId = libraryItemId
    stallDetector.reset()
    if (stalledBook) {
      stalledBook = false
      applyPreferences()
    }
  }

  private fun onOffloadedBuffering() {
    when (stallDetector.onBuffering(exoPlayer.currentPosition, SystemClock.elapsedRealtime())) {
      OffloadStallDetector.Action.None -> Unit
      OffloadStallDetector.Action.Flush -> {
        bark(LogPriority.WARN) {
          "Offloaded playback stuck at ${exoPlayer.currentPosition}ms (speed=${exoPlayer.playbackParameters.speed}); " +
            "flushing"
        }
        exoPlayer.seekTo(exoPlayer.currentMediaItemIndex, exoPlayer.currentPosition)
      }
      OffloadStallDetector.Action.StopOffloading -> {
        bark(LogPriority.WARN) {
          "Offloaded playback stuck again at ${exoPlayer.currentPosition}ms " +
            "(speed=${exoPlayer.playbackParameters.speed}); decoding this book instead"
        }
        stalledBook = true
        // Leaving offload flushes the pipeline itself
        applyPreferences()
      }
    }
  }

  fun setEqualizerEnabled(enabled: Boolean) {
    equalizerEnabled = enabled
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
    _diagnostics.update { it.copy(offloadSettingEnabled = settingEnabled, equalizerEnabled = equalizerEnabled) }
    val preferences = audioOffloadPreferences(enabled = settingEnabled && !equalizerEnabled && !stalledBook)
    val current = exoPlayer.trackSelectionParameters
    if (current.audioOffloadPreferences == preferences) return

    exoPlayer.trackSelectionParameters = current.buildUpon()
      .setAudioOffloadPreferences(preferences)
      .build()

    val leavingOffload = preferences.audioOffloadMode == AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
    if (leavingOffload && isPlayingOffloaded && exoPlayer.playbackState != Player.STATE_IDLE) {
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
