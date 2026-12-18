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
import dev.chrisbanes.haze.glass.GlassDefaults
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.GlassStyleScope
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
    prominent: Boolean,
    isDark: () -> Boolean,
    background: () -> Color,
    tint: () -> Color,
  ): Modifier = Modifier.hazeGlass(
    input = HazeInput.Sources(state),
    // The regular optics are what sit well beside the system's own glass. More blur, or a heavier
    // tint, hides the refraction and leaves a frosted panel.
    style = GlassStyle.regular.then {
      if (isDark()) darkAppearance() else lightAppearance()
      shape(shape)
      backgroundColor(background())
      tint(tint().copy(alpha = if (prominent) ProminentTintAlpha else TintAlpha))
      if (!outlined) edgeOutline(Color.Transparent, 0.dp)
      pressed { lightingIntensity(1f) }
    },
  )
}

private const val TintAlpha = 0.35f
private const val ProminentTintAlpha = 0.9f

// The regular style picks between these from the system's setting alone, and these are its values

private fun GlassStyleScope.lightAppearance() {
  specularIntensity(GlassDefaults.specularIntensity)
  edgeShadow(GlassDefaults.edgeShadow)
  ambientResponse(GlassDefaults.ambientResponse)
  contrast(GlassDefaults.contrast)
  whitePoint(GlassDefaults.whitePoint)
  chromaMultiplier(GlassDefaults.chromaMultiplier)
  edgeOutline(Color.Black.copy(alpha = 0.58f), 0.7.dp, topAndBottomStrength = 0.42f)
  rimHighlight(0.7f, 1.dp, 0f)
}

private fun GlassStyleScope.darkAppearance() {
  specularIntensity(0.38f)
  edgeShadow(Color.Black.copy(alpha = 0.32f))
  ambientResponse(0.08f)
  contrast(-0.31f)
  whitePoint(-0.23f)
  chromaMultiplier(1.25f)
  edgeOutline(Color.Black.copy(alpha = 0.6f), 0.7.dp, topAndBottomStrength = 0.1f)
  rimHighlight(0.25f, 1.dp, 0f)
}
