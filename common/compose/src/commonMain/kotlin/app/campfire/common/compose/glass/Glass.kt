// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose.glass

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.campfire.common.compose.theme.LocalUseDarkColors

/** Creates the glass a platform draws its floating surfaces with. Only the iOS app provides one. */
fun interface GlassFactory {
  fun createBackdrop(): GlassBackdrop
}

/**
 * Content that glass surfaces show through, and the glass drawn over it. A surface must sit beside
 * the [source], not inside it, or it would have to draw itself.
 */
@Stable
interface GlassBackdrop {
  /** Marks the content that shows through this backdrop's surfaces. */
  fun source(): Modifier

  /**
   * Draws glass behind the content it's applied to. [background] stands in wherever the [source]
   * draws nothing, so the glass looks the same over an empty page as over content. [tint] is the
   * color the surface would have if it were solid. Both can read animating state. [isDark] is
   * the app's theme, which can differ from the system's. [outlined] draws a hairline around the shape.
   * [prominent] glass is mostly its [tint], for the one control that should stand out.
   */
  fun surface(
    shape: RoundedCornerShape,
    outlined: Boolean,
    prominent: Boolean,
    isDark: () -> Boolean,
    background: () -> Color,
    tint: () -> Color,
  ): Modifier
}

/** Null wherever surfaces stay solid, which is everywhere but iOS 26 and up. */
val LocalGlassFactory = staticCompositionLocalOf<GlassFactory?> { null }

/** The backdrop behind the current content, for a surface floating over it to draw glass from. */
val LocalGlassBackdrop = compositionLocalOf<GlassBackdrop?> { null }

@Composable
fun rememberGlassBackdrop(): GlassBackdrop? {
  val factory = LocalGlassFactory.current
  return remember(factory) { factory?.createBackdrop() }
}

/** A [GlassBackdrop.surface] over the [LocalGlassBackdrop], or null where surfaces stay solid. */
@Composable
fun rememberGlassSurface(
  shape: RoundedCornerShape,
  tint: Color,
  outlined: Boolean = true,
  prominent: Boolean = false,
): Modifier? {
  val backdrop = LocalGlassBackdrop.current
  val currentBackground by rememberUpdatedState(MaterialTheme.colorScheme.background)
  val currentTint by rememberUpdatedState(tint)
  val isDark by rememberUpdatedState(LocalUseDarkColors.current)
  return remember(backdrop, shape, outlined, prominent) {
    backdrop?.surface(
      shape = shape,
      outlined = outlined,
      prominent = prominent,
      isDark = { isDark },
      background = { currentBackground },
      tint = { currentTint },
    )
  }
}

fun Modifier.glassSource(backdrop: GlassBackdrop?): Modifier =
  if (backdrop != null) then(backdrop.source()) else this
