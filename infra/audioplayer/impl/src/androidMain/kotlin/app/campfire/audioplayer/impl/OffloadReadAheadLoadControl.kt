// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.MediaSource.MediaPeriodId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.trackselection.ExoTrackSelection
import androidx.media3.exoplayer.upstream.Allocator

/**
 * Keeps at least [minReadAheadBytes] of audio loaded ahead while the audio hardware decodes it
 * ("offload"), on top of whatever [delegate] asks for.
 *
 * Offloaded audio is drawn from the player in large chunks (512 KiB on a Pixel 9), and audio
 * already handed over still counts as buffered. A time-based buffer smaller than one chunk, such
 * as 30s of a 125 kbps book, can be emptied by a single draw: the player then stops playback to
 * buffer, the position stops advancing, the buffered duration never drops below the point where
 * loading resumes, and playback flips between playing and buffering until it's stopped.
 *
 * [offloadedBitrate] is the offloaded track's bitrate in bits per second, zero or less if it's
 * offloaded at an unknown bitrate, or null when nothing is offloaded.
 *
 * Every call is forwarded explicitly: `by` delegation skips the interface's Java default methods,
 * whose bodies throw, and ExoPlayer calls those (the [PlayerId] overloads).
 */
@OptIn(UnstableApi::class)
internal class OffloadReadAheadLoadControl(
  private val delegate: LoadControl,
  private val offloadedBitrate: () -> Int?,
  private val minReadAheadBytes: Long = DEFAULT_MIN_READ_AHEAD_BYTES,
) : LoadControl {

  override fun onPrepared(playerId: PlayerId) = delegate.onPrepared(playerId)

  override fun onTracksSelected(
    parameters: LoadControl.Parameters,
    trackGroups: TrackGroupArray,
    trackSelections: Array<out ExoTrackSelection?>,
  ) = delegate.onTracksSelected(parameters, trackGroups, trackSelections)

  override fun onStopped(playerId: PlayerId) = delegate.onStopped(playerId)

  override fun onReleased(playerId: PlayerId) = delegate.onReleased(playerId)

  override fun getAllocator(playerId: PlayerId): Allocator = delegate.getAllocator(playerId)

  override fun getBackBufferDurationUs(playerId: PlayerId): Long =
    delegate.getBackBufferDurationUs(playerId)

  override fun retainBackBufferFromKeyframe(playerId: PlayerId): Boolean =
    delegate.retainBackBufferFromKeyframe(playerId)

  override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean =
    delegate.shouldStartPlayback(parameters)

  override fun shouldContinuePreloading(
    playerId: PlayerId,
    timeline: Timeline,
    mediaPeriodId: MediaPeriodId,
    bufferedDurationUs: Long,
  ): Boolean = delegate.shouldContinuePreloading(playerId, timeline, mediaPeriodId, bufferedDurationUs)

  override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
    // Always consult the delegate, so its own loading state stays current
    val delegateWantsMore = delegate.shouldContinueLoading(parameters)
    val bitrate = offloadedBitrate() ?: return delegateWantsMore
    val bitsPerSecond = bitrate.takeIf { it > 0 } ?: UNKNOWN_BITRATE_ASSUMPTION
    val bufferedBytes = parameters.bufferedDurationUs * bitsPerSecond / 8 / C.MICROS_PER_SECOND
    return delegateWantsMore || bufferedBytes < minReadAheadBytes
  }

  companion object {
    /** Twice the largest offload draw seen, so one draw never empties what's been handed over. */
    const val DEFAULT_MIN_READ_AHEAD_BYTES = 1024L * 1024L

    /**
     * Low for an audiobook, so an unknown bitrate errs toward loading more. Offloaded audio is
     * handed to a buffer the system has already sized for it, so the extra costs no memory here.
     */
    const val UNKNOWN_BITRATE_ASSUMPTION = 32_000
  }
}
