// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.expanded.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.campfire.audioplayer.AudioPlayer
import app.campfire.common.compose.glass.LocalGlassBackdrop
import app.campfire.common.compose.glass.glassSource
import app.campfire.common.compose.glass.rememberGlassBackdrop
import app.campfire.common.compose.glass.rememberGlassSurface
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.PlatformIcon
import app.campfire.common.compose.icons.rounded.EditAudio
import app.campfire.common.compose.icons.rounded.Pause
import app.campfire.common.compose.icons.rounded.PlayArrow
import app.campfire.common.compose.icons.rounded.SkipNext
import app.campfire.common.compose.icons.rounded.SkipPrevious
import app.campfire.sessions.ui.composables.ForwardIcon
import app.campfire.sessions.ui.composables.RewindIcon
import campfire.features.sessions.ui.generated.resources.Res
import campfire.features.sessions.ui.generated.resources.action_play_pause
import campfire.features.sessions.ui.generated.resources.action_skip_next
import campfire.features.sessions.ui.generated.resources.action_skip_previous
import org.jetbrains.compose.resources.stringResource

/**
 * The transport on iOS: one row, with play and the time skips on round glass and the chapter skips
 * bare at either end. It scales with the width it's given.
 */
@Composable
internal fun GlassPlaybackActions(
  state: AudioPlayer.State,
  isInteracting: Boolean,
  onSkipPreviousClick: () -> Unit,
  onRewindClick: () -> Unit,
  onPlayPauseClick: () -> Unit,
  onForwardClick: () -> Unit,
  onSkipNextClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp),
  ) {
    val scale = (maxWidth / DesignWidth).coerceIn(0.7f, 1.2f)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier
        .widthIn(max = 480.dp)
        .fillMaxWidth(),
    ) {
      BareButton(onSkipPreviousClick, 48.dp * scale) {
        PlatformIcon(
          CampfireIcons.Rounded.SkipPrevious,
          contentDescription = stringResource(Res.string.action_skip_previous),
          size = 32.dp * scale,
        )
      }
      GlassButton(onRewindClick, 60.dp * scale) {
        RewindIcon(size = 34.dp * scale)
      }
      PlayPauseGlassButton(
        state = state,
        isInteracting = isInteracting,
        onClick = onPlayPauseClick,
        size = 80.dp * scale,
      )
      GlassButton(onForwardClick, 60.dp * scale) {
        ForwardIcon(size = 34.dp * scale)
      }
      BareButton(onSkipNextClick, 48.dp * scale) {
        PlatformIcon(
          CampfireIcons.Rounded.SkipNext,
          contentDescription = stringResource(Res.string.action_skip_next),
          size = 32.dp * scale,
        )
      }
    }
  }
}

@Composable
private fun PlayPauseGlassButton(
  state: AudioPlayer.State,
  isInteracting: Boolean,
  onClick: () -> Unit,
  size: Dp,
) {
  val isEnabled = state != AudioPlayer.State.Finished && state != AudioPlayer.State.Buffering && !isInteracting
  GlassButton(
    onClick = onClick,
    size = size,
    enabled = isEnabled,
    color = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary,
    prominent = true,
  ) {
    AnimatedContent(
      targetState = when {
        state == AudioPlayer.State.Buffering -> PlayButtonState.Buffering
        isInteracting -> PlayButtonState.Interacting
        state == AudioPlayer.State.Playing -> PlayButtonState.Playing
        else -> PlayButtonState.Paused
      },
      transitionSpec = { fadeIn() togetherWith fadeOut() },
      contentAlignment = Alignment.Center,
    ) { buttonState ->
      if (buttonState == PlayButtonState.Buffering) {
        CircularProgressIndicator(
          color = LocalContentColor.current,
          strokeWidth = 3.dp,
          modifier = Modifier.size(size * 0.45f),
        )
      } else {
        PlatformIcon(
          when (buttonState) {
            PlayButtonState.Interacting -> CampfireIcons.Rounded.EditAudio
            PlayButtonState.Playing -> CampfireIcons.Rounded.Pause
            else -> CampfireIcons.Rounded.PlayArrow
          },
          contentDescription = stringResource(Res.string.action_play_pause),
          size = size * 0.5f,
        )
      }
    }
  }
}

@Composable
private fun GlassButton(
  onClick: () -> Unit,
  size: Dp,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
  contentColor: Color = LocalContentColor.current,
  prominent: Boolean = false,
  content: @Composable BoxScope.() -> Unit,
) {
  val shape = RoundedCornerShape(size / 2)
  val surface = rememberGlassSurface(shape, color, prominent = prominent)
    ?: Modifier.background(color, shape)
  CompositionLocalProvider(LocalContentColor provides contentColor) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = modifier
        .size(size)
        .then(surface)
        .clip(shape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
      content = content,
    )
  }
}

@Composable
private fun BareButton(
  onClick: () -> Unit,
  size: Dp,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(size / 2))
      .clickable(role = Role.Button, onClick = onClick),
    content = content,
  )
}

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

/** The width the sizes above are drawn for, that of an iPhone's player less its margins. */
private val DesignWidth = 354.dp
