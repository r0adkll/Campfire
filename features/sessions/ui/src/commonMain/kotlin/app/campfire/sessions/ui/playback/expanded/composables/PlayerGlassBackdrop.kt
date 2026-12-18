// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.expanded.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.campfire.common.compose.glass.LocalGlassBackdrop
import app.campfire.common.compose.glass.glassSource
import app.campfire.common.compose.glass.rememberGlassBackdrop

/**
 * Draws [color] behind [content], and lets glass in the content take its light from it. Does nothing
 * but show the content where surfaces are solid.
 */
@Composable
internal fun PlayerGlassBackdrop(
  color: Color,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val backdrop = rememberGlassBackdrop()
  Box(modifier) {
    if (backdrop != null) {
      Box(
        Modifier
          .matchParentSize()
          .glassSource(backdrop)
          .background(color),
      )
    }
    CompositionLocalProvider(LocalGlassBackdrop provides backdrop, content = content)
  }
}
