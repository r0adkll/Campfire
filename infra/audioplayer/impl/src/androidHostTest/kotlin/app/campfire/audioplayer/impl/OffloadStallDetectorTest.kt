// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl

import app.campfire.audioplayer.impl.OffloadStallDetector.Action
import kotlin.test.Test
import kotlin.test.assertEquals

class OffloadStallDetectorTest {

  private val detector = OffloadStallDetector()

  /** The stall as captured: buffering every ~270ms at a frozen position. */
  private fun stall(positionMs: Long, startMs: Long): List<Action> =
    (0 until 3).map { detector.onBuffering(positionMs, startMs + it * 270L) }

  @Test
  fun `flushes once buffering repeats at a frozen position`() {
    assertEquals(listOf(Action.None, Action.None, Action.Flush), stall(247_226, startMs = 0))
  }

  @Test
  fun `ignores buffering while the position moves on`() {
    assertEquals(Action.None, detector.onBuffering(10_000, 0))
    assertEquals(Action.None, detector.onBuffering(12_000, 300))
    assertEquals(Action.None, detector.onBuffering(14_000, 600))
  }

  @Test
  fun `ignores occasional buffering at the same position`() {
    assertEquals(Action.None, detector.onBuffering(10_000, 0))
    assertEquals(Action.None, detector.onBuffering(10_000, 5_000))
    assertEquals(Action.None, detector.onBuffering(10_000, 10_000))
  }

  @Test
  fun `the flush's own buffering starts a new count`() {
    stall(247_226, startMs = 0)

    assertEquals(Action.None, detector.onBuffering(247_226, 600))
  }

  @Test
  fun `stops offloading when the stall returns soon after a flush`() {
    stall(247_226, startMs = 0)

    assertEquals(Action.StopOffloading, stall(300_000, startMs = 60_000).last())
  }

  @Test
  fun `flushes again when the stall returns much later`() {
    stall(247_226, startMs = 0)

    assertEquals(Action.Flush, stall(900_000, startMs = 10 * 60_000).last())
  }

  @Test
  fun `a new book starts afresh`() {
    stall(247_226, startMs = 0)
    detector.reset()

    assertEquals(Action.Flush, stall(5_000, startMs = 30_000).last())
  }
}
