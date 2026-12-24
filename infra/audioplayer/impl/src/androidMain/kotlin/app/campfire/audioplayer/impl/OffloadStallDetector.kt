// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl

import kotlin.math.abs

/**
 * Spots offloaded playback that has stopped advancing and keeps flipping between playing and
 * buffering at the same position, a loop that never ends by itself.
 *
 * On some devices (a Pixel 9 at speeds other than 1x) the audio hardware and the player disagree
 * about the position of offloaded audio, and the player can stop feeding the hardware while
 * believing it's buffered. A flush, a seek to where playback already is, can get it going again. If
 * that doesn't hold, offload is given up for the rest of the book.
 *
 * Feed it each time the player starts buffering while it means to play offloaded audio.
 */
internal class OffloadStallDetector(
  private val bufferingsToStall: Int = 3,
  private val stallWindowMs: Long = 2_000,
  private val repeatWindowMs: Long = 5 * 60_000,
) {

  enum class Action {
    /** Not stuck, or not yet sure. */
    None,

    /** Stuck: flush the pipeline. */
    Flush,

    /** Stuck again soon after a flush: stop offloading this book. */
    StopOffloading,
  }

  private var stuckPositionMs = NO_POSITION
  private var firstBufferingAtMs = 0L
  private var bufferings = 0
  private var lastRecoveryAtMs: Long? = null

  fun onBuffering(positionMs: Long, nowMs: Long): Action {
    val samePosition = stuckPositionMs != NO_POSITION &&
      abs(positionMs - stuckPositionMs) <= POSITION_TOLERANCE_MS
    if (!samePosition || nowMs - firstBufferingAtMs > stallWindowMs) {
      stuckPositionMs = positionMs
      firstBufferingAtMs = nowMs
      bufferings = 1
      return Action.None
    }

    bufferings++
    if (bufferings < bufferingsToStall) return Action.None

    // The flush itself buffers at this position, which starts a new count
    stuckPositionMs = NO_POSITION
    val previousRecoveryAtMs = lastRecoveryAtMs
    lastRecoveryAtMs = nowMs
    return if (previousRecoveryAtMs != null && nowMs - previousRecoveryAtMs <= repeatWindowMs) {
      Action.StopOffloading
    } else {
      Action.Flush
    }
  }

  /** Forgets everything, for a new book. */
  fun reset() {
    stuckPositionMs = NO_POSITION
    bufferings = 0
    lastRecoveryAtMs = null
  }

  private companion object {
    const val NO_POSITION = Long.MIN_VALUE

    // The stuck position is reported identically each time; allow for rounding
    const val POSITION_TOLERANCE_MS = 100L
  }
}
