// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose.icons

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The platform's own symbols, for the [CampfireIcons] it has an equivalent of. */
interface PlatformSymbols {
  /** The symbol for [icon], drawn in black in a square [size] wide, or null when there is none. */
  @Composable
  fun painter(icon: ImageVector, size: Dp): Painter?
}

/** Null where every icon is Campfire's own, which is everywhere but iOS. */
val LocalPlatformSymbols = staticCompositionLocalOf<PlatformSymbols?> { null }

/** An [Icon] that gives way to the platform's own symbol for [icon], where there is one. */
@Composable
fun PlatformIcon(
  icon: ImageVector,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  size: Dp = 24.dp,
  tint: Color = LocalContentColor.current,
) {
  val symbol = LocalPlatformSymbols.current?.painter(icon, size)
  if (symbol != null) {
    Icon(symbol, contentDescription, modifier.size(size), tint)
  } else {
    Icon(icon, contentDescription, modifier.size(size), tint)
  }
}
