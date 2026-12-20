// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets.snapshot

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Tells a seek from ordinary playback, by where the last reported position says the player
 * should be by now.
 *
 * A widget that counts the position up on its own only needs telling when playback stops following
 * the clock: a skip, a scrub, a new chapter.
 */
class PlaybackDrift(
  private val tolerance: Duration = 3.seconds,
) {
  private var lastPosition: Duration? = null
  private var lastAtMillis = 0L

  /** Whether [position] is somewhere playback alone wouldn't have reached since the last call. */
  fun jumped(position: Duration, atMillis: Long, playing: Boolean, speed: Float): Boolean {
    val previous = lastPosition
    val elapsed = (atMillis - lastAtMillis).milliseconds
    lastPosition = position
    lastAtMillis = atMillis
    if (previous == null) return false

    val expected = if (playing) previous + elapsed * speed.toDouble() else previous
    return (position - expected).absoluteValue > tolerance
  }
}
