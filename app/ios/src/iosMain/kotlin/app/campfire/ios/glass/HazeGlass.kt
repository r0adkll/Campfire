// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.glass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.glass.GlassBackdrop
import app.campfire.common.compose.glass.GlassFactory
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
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
    outlined: Boolean,
    background: () -> Color,
    tint: () -> Color,
  ): Modifier = Modifier.hazeGlass(
    input = HazeInput.Sources(state),
    // The regular optics are what sit well beside the system's own glass. More blur, or a heavier
    // tint, hides the refraction and leaves a frosted panel.
    style = GlassStyle.regular.then {
      shape(shape)
      backgroundColor(background())
      tint(tint().copy(alpha = TintAlpha))
      if (!outlined) edgeOutline(Color.Transparent, 0.dp)
      pressed { lightingIntensity(1f) }
    },
  )
}

private const val TintAlpha = 0.35f
