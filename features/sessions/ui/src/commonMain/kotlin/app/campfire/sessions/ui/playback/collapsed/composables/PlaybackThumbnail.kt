// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.collapsed.composables

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.campfire.audioplayer.model.RunningTimer
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.CloudSync
import app.campfire.common.compose.icons.rounded.DeleteSweep
import app.campfire.common.compose.icons.rounded.Snooze
import app.campfire.common.compose.theme.CampfireTheme
import app.campfire.sessions.ui.composables.Thumbnail
import app.campfire.sessions.ui.playback.AvailableSync
import app.campfire.sessions.ui.playback.SharedImage
import app.campfire.sessions.ui.playback.collapsed.ActionState.Dispose
import app.campfire.sessions.ui.playback.collapsed.PlaybackBarDragState

internal val ThumbnailPadding = 4.dp
internal val ThumbnailCornerRadius = 8.dp

@Composable
internal fun SharedTransitionScope.PlaybackThumbnail(
  thumbnailUrl: String?,
  thumbnailContentDescription: String?,
  animatedVisibilityScope: AnimatedVisibilityScope,
  runningTimer: RunningTimer?,
  availableSync: AvailableSync?,
  dragState: PlaybackBarDragState,
  cornerRadius: Dp = ThumbnailCornerRadius,
) {
  Box(
    modifier = Modifier.padding(ThumbnailPadding),
    contentAlignment = Alignment.Center,
  ) {
    Thumbnail(
      imageUrl = thumbnailUrl,
      contentDescription = thumbnailContentDescription,
      cornerRadius = cornerRadius,
      modifier = Modifier
        .sharedElement(
          rememberSharedContentState(SharedImage),
          animatedVisibilityScope = animatedVisibilityScope,
        ),
    )

    // Sleep / Snooze Icon
    AnimatedVisibleIcon(
      visible = availableSync == null &&
        runningTimer != null &&
        dragState.actionState != Dispose,
      imageVector = CampfireIcons.Rounded.Snooze,
      containerColor = NeutralIconScrim,
      contentColor = Color.White,
      visibleCornerRadius = cornerRadius,
    )

    // Delete/Dispose Icon
    AnimatedVisibleIcon(
      visible = dragState.actionState == Dispose,
      imageVector = CampfireIcons.Rounded.DeleteSweep,
      containerColor = ErrorIconScrim,
      contentColor = MaterialTheme.colorScheme.onError,
      visibleCornerRadius = cornerRadius,
    )

    // AvailableSync
    AnimatedVisibleIcon(
      visible = availableSync != null && dragState.actionState != Dispose,
      imageVector = CampfireIcons.Rounded.CloudSync,
      containerColor = SuccessIconScrim,
      contentColor = CampfireTheme.colorScheme.onSuccess,
      visibleCornerRadius = cornerRadius,
    )
  }
}

@Composable
private fun AnimatedVisibleIcon(
  visible: Boolean,
  imageVector: ImageVector,
  containerColor: Color,
  contentColor: Color,
  visibleCornerRadius: Dp,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = modifier,
  ) {
    val cornerRadius by transition.animateDp {
      if (it == EnterExitState.Visible) visibleCornerRadius else 28.dp
    }

    val size by transition.animateDp {
      if (it == EnterExitState.Visible) 56.dp else 0.dp
    }

    Box(
      modifier = Modifier
        .background(
          color = containerColor,
          shape = RoundedCornerShape(cornerRadius),
        )
        .size(size),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector,
        contentDescription = null,
        tint = contentColor,
      )
    }
  }
}

val NeutralIconScrim: Color
  @Composable get() = MaterialTheme.colorScheme.scrim.copy(0.4f)

val ErrorIconScrim: Color
  @Composable get() = MaterialTheme.colorScheme.error.copy(0.6f)

val SuccessIconScrim: Color
  @Composable get() = CampfireTheme.colorScheme.success.copy(0.6f)
