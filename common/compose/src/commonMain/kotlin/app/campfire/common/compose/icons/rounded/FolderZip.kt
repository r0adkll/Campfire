// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose.icons.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.icons.CampfireIcons

val CampfireIcons.Rounded.FolderZip: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
  ImageVector.Builder(
    name = "FolderZip",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 960f,
    viewportHeight = 960f,
  ).apply {
    path(fill = SolidColor(Color.Black)) {
      moveTo(640f, 480f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(-80f)
      close()
      moveTo(640f, 560f)
      horizontalLineToRelative(-80f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      close()
      moveTo(640f, 640f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(-80f)
      close()
      moveTo(447f, 320f)
      lineToRelative(-80f, -80f)
      lineTo(160f, 240f)
      verticalLineToRelative(480f)
      horizontalLineToRelative(400f)
      verticalLineToRelative(-80f)
      horizontalLineToRelative(80f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(160f)
      verticalLineToRelative(-400f)
      lineTo(640f, 320f)
      verticalLineToRelative(80f)
      horizontalLineToRelative(-80f)
      verticalLineToRelative(-80f)
      lineTo(447f, 320f)
      close()
      moveTo(160f, 800f)
      quadToRelative(-33f, 0f, -56.5f, -23.5f)
      reflectiveQuadTo(80f, 720f)
      verticalLineToRelative(-480f)
      quadToRelative(0f, -33f, 23.5f, -56.5f)
      reflectiveQuadTo(160f, 160f)
      horizontalLineToRelative(207f)
      quadToRelative(16f, 0f, 30.5f, 6f)
      reflectiveQuadToRelative(25.5f, 17f)
      lineToRelative(57f, 57f)
      horizontalLineToRelative(320f)
      quadToRelative(33f, 0f, 56.5f, 23.5f)
      reflectiveQuadTo(880f, 320f)
      verticalLineToRelative(400f)
      quadToRelative(0f, 33f, -23.5f, 56.5f)
      reflectiveQuadTo(800f, 800f)
      lineTo(160f, 800f)
      close()
      moveTo(160f, 720f)
      verticalLineToRelative(-480f)
      verticalLineToRelative(480f)
      close()
    }
  }.build()
}
