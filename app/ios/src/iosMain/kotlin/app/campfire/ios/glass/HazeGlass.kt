// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.glass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.campfire.common.compose.glass.GlassBackdrop
import app.campfire.common.compose.glass.GlassFactory
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource

/** Glass drawn in Compose, so the surfaces wearing it keep their gestures and shared elements. */
object HazeGlassFactory : GlassFactory {
  override fun createBackdrop(): GlassBackdrop = HazeGlassBackdrop()
}

private class HazeGlassBackdrop : GlassBackdrop {
  private val state = HazeState()

  override fun source(): Modifier = Modifier.hazeSource(state)

  override fun surface(
    shape: RoundedCornerShape,
    background: () -> Color,
    tint: () -> Color,
  ): Modifier = Modifier.hazeGlass(
    input = HazeInput.Sources(state),
    style = GlassStyle.regular.then {
      shape(shape)
      backgroundColor(background())
      tint(tint())
      // Fully diffused, so text passing behind doesn't compete with the surface's own
      optics { copy(depth = OpticalSizeValue.Fixed(1f)) }
    },
  )
}
