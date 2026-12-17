// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.expanded

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.SystemSideInsets
import app.campfire.core.model.Session
import app.campfire.libraries.api.LibraryItemValidation
import app.campfire.sessions.ui.playback.OutputDeviceUiState
import app.campfire.sessions.ui.playback.PlayerUiState
import app.campfire.sessions.ui.playback.SyncUiState
import app.campfire.sessions.ui.playback.VolumeUiState
import app.campfire.sessions.ui.playback.expanded.composables.ExpandedItemImage
import com.slack.circuit.overlay.OverlayHost

/**
 * The player body for a display that is both wide and tall, as the iPhone Duo is when open: the
 * cover in one half and everything else in the other, with the fold falling between them.
 */
@Composable
internal fun SharedTransitionScope.SideBySidePlaybackContent(
  overlayHost: OverlayHost,

  session: Session?,
  playerState: PlayerUiState,
  syncState: SyncUiState,
  itemValidation: LibraryItemValidation,
  playbackHistoryEnabled: Boolean,
  volumeState: VolumeUiState?,
  outputDeviceState: OutputDeviceUiState?,

  onItemClick: (Session) -> Unit,

  animatedVisibilityScope: AnimatedVisibilityScope,
  modifier: Modifier = Modifier,
) {
  Row(modifier) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .padding(start = 32.dp, end = FoldMargin, top = 32.dp, bottom = 32.dp),
    ) {
      ExpandedItemImage(
        currentMetadata = playerState.metadata,
        runningTimer = playerState.timer,
        session = session,
        animatedVisibilityScope = animatedVisibilityScope,
        size = Dp.Unspecified,
        modifier = Modifier
          .aspectRatio(1f)
          .clickable { session?.let(onItemClick) },
      )
    }

    Column(
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .padding(start = FoldMargin)
        .windowInsetsPadding(SystemSideInsets),
    ) {
      PlaybackTitles(
        session = session,
        playerState = playerState,
        itemValidation = itemValidation,
      )

      Spacer(Modifier.height(24.dp))

      Column(Modifier.widthIn(max = ControlsMaxWidth)) {
        PlaybackControls(
          playerState = playerState,
          syncState = syncState,
          useCompactActions = false,
        )

        Spacer(Modifier.height(16.dp))

        PlaybackTools(
          overlayHost = overlayHost,
          session = session,
          playerState = playerState,
          playbackHistoryEnabled = playbackHistoryEnabled,
          volumeState = volumeState,
          outputDeviceState = outputDeviceState,
        )
      }
    }
  }
}

/** Half the 40 pt that iOS reports for the iPhone Duo's fold. */
private val FoldMargin = 20.dp

/** How far the controls spread before they stop growing with the window, side margins included. */
internal val ControlsMaxWidth = 530.dp
