// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl

import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.upstream.Allocator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@UnstableApi
class OffloadReadAheadLoadControlTest {

  private val delegate = StubLoadControl()
  private var offloadedBitrate: Int? = null
  private val loadControl = OffloadReadAheadLoadControl(
    delegate = delegate,
    offloadedBitrate = { offloadedBitrate },
  )

  @Test
  fun `defers to the delegate when the audio isn't offloaded`() {
    delegate.continueLoading = false

    assertFalse(loadControl.shouldContinueLoading(buffered(seconds = 30)))
  }

  @Test
  fun `keeps loading an offloaded book while less than a chunk-safe amount is ahead`() {
    // The case that stalled: a full 30s buffer of a 125 kbps book (~469 KB) is less than a
    // single 512 KiB offload draw, and the delegate stops loading at 30s
    offloadedBitrate = 125_588
    delegate.continueLoading = false

    assertTrue(loadControl.shouldContinueLoading(buffered(seconds = 30)))
  }

  @Test
  fun `stops loading an offloaded book once enough bytes are ahead`() {
    offloadedBitrate = 125_588
    delegate.continueLoading = false

    // ~1.9 MB ahead
    assertFalse(loadControl.shouldContinueLoading(buffered(seconds = 120)))
  }

  @Test
  fun `a low bitrate needs more time ahead to cover the same bytes`() {
    offloadedBitrate = 32_000
    delegate.continueLoading = false

    // 120s of 32 kbps is 480 KB, still under one draw
    assertTrue(loadControl.shouldContinueLoading(buffered(seconds = 120)))
    // 300s is 1.2 MB
    assertFalse(loadControl.shouldContinueLoading(buffered(seconds = 300)))
  }

  @Test
  fun `an unknown offloaded bitrate is assumed low`() {
    offloadedBitrate = -1
    delegate.continueLoading = false

    assertTrue(loadControl.shouldContinueLoading(buffered(seconds = 120)))
    assertFalse(loadControl.shouldContinueLoading(buffered(seconds = 300)))
  }

  @Test
  fun `keeps loading whenever the delegate wants to, and always consults it`() {
    offloadedBitrate = 125_588
    delegate.continueLoading = true

    assertTrue(loadControl.shouldContinueLoading(buffered(seconds = 120)))
    assertEquals(1, delegate.continueLoadingCalls)
  }

  @Test
  fun `forwards the calls ExoPlayer makes to the delegate`() {
    val wrapped = OffloadReadAheadLoadControl(
      delegate = DefaultLoadControl.Builder()
        .setBackBuffer(10_000, true)
        .build(),
      offloadedBitrate = { null },
    )

    wrapped.onPrepared(PlayerId.UNSET)
    assertEquals(10_000_000, wrapped.getBackBufferDurationUs(PlayerId.UNSET))
    assertTrue(wrapped.retainBackBufferFromKeyframe(PlayerId.UNSET))
    wrapped.onStopped(PlayerId.UNSET)
    wrapped.onReleased(PlayerId.UNSET)
  }

  @Test
  fun `leaves the decision to start playback to the delegate`() {
    offloadedBitrate = 125_588

    delegate.startPlayback = false
    assertFalse(loadControl.shouldStartPlayback(buffered(seconds = 5)))
    delegate.startPlayback = true
    assertTrue(loadControl.shouldStartPlayback(buffered(seconds = 5)))
  }

  private fun buffered(seconds: Long) = LoadControl.Parameters(
    PlayerId.UNSET,
    Timeline.EMPTY,
    LoadControl.EMPTY_MEDIA_PERIOD_ID,
    0L,
    seconds * C.MICROS_PER_SECOND,
    1f,
    true,
    false,
    C.TIME_UNSET,
    C.TIME_UNSET,
  )

  private class StubLoadControl : LoadControl {
    var continueLoading = false
    var continueLoadingCalls = 0
    var startPlayback = false

    override fun getAllocator(playerId: PlayerId): Allocator = error("unused")

    override fun shouldContinueLoading(parameters: LoadControl.Parameters): Boolean {
      continueLoadingCalls++
      return continueLoading
    }

    override fun shouldStartPlayback(parameters: LoadControl.Parameters): Boolean = startPlayback
  }
}
