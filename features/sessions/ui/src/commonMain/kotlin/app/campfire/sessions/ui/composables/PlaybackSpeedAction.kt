// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.composables

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.PlatformIcon
import app.campfire.common.compose.icons.rounded.Speed
import app.campfire.common.compose.widgets.IconButtonTooltip
import app.campfire.core.extensions.readableHundredths
import campfire.features.sessions.ui.generated.resources.Res
import campfire.features.sessions.ui.generated.resources.action_playback_speed
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlaybackSpeedAction(
  playbackSpeed: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (playbackSpeed == 1f) {
    val label = stringResource(Res.string.action_playback_speed)
    IconButtonTooltip(
      text = label,
      modifier = modifier,
    ) {
      IconButton(
        onClick = onClick,
      ) {
        PlatformIcon(CampfireIcons.Rounded.Speed, contentDescription = label)
      }
    }
  } else {
    Box(
      modifier = modifier
        .clip(RoundedCornerShape(16.dp))
        .width(96.dp)
        .height(48.dp)
        .clickable(onClick = onClick),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "${playbackSpeed.readableHundredths}x",
        fontSize = 18.sp,
        fontWeight = FontWeight.ExtraBold,
      )
    }
  }
}
