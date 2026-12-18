// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.expanded

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.campfire.audioplayer.model.EqualizerState
import app.campfire.audioplayer.ui.cast.CastButton
import app.campfire.common.compose.LocalWindowSizeClass
import app.campfire.common.compose.SystemSideInsets
import app.campfire.common.compose.layout.isLandscapePhone
import app.campfire.common.compose.layout.isSupportingPaneEnabled
import app.campfire.common.compose.theme.PaytoneOneFontFamily
import app.campfire.common.compose.widgets.MarqueeText
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState
import app.campfire.core.extensions.fluentIf
import app.campfire.core.model.Session
import app.campfire.libraries.api.LibraryItemValidation
import app.campfire.libraries.api.screen.LibraryItemScreen
import app.campfire.sessions.ui.composables.OutputDeviceControl
import app.campfire.sessions.ui.composables.VolumeControl
import app.campfire.sessions.ui.playback.DefaultNonThemedContentColor
import app.campfire.sessions.ui.playback.DefaultNonThemedSheetColor
import app.campfire.sessions.ui.playback.OutputDeviceUiState
import app.campfire.sessions.ui.playback.PlaybackUiState
import app.campfire.sessions.ui.playback.PlayerUiEvent
import app.campfire.sessions.ui.playback.PlayerUiState
import app.campfire.sessions.ui.playback.QueueUiEvent
import app.campfire.sessions.ui.playback.QueueUiState
import app.campfire.sessions.ui.playback.SharedBounds
import app.campfire.sessions.ui.playback.SyncUiEvent
import app.campfire.sessions.ui.playback.SyncUiState
import app.campfire.sessions.ui.playback.VolumeUiState
import app.campfire.sessions.ui.playback.collapsed.ShadowElevation
import app.campfire.sessions.ui.playback.collapsed.TonalElevation
import app.campfire.sessions.ui.playback.expanded.composables.ActionRow
import app.campfire.sessions.ui.playback.expanded.composables.AvailableSyncButton
import app.campfire.sessions.ui.playback.expanded.composables.BookTimeProgressIndicator
import app.campfire.sessions.ui.playback.expanded.composables.CompactActionsCoverThreshold
import app.campfire.sessions.ui.playback.expanded.composables.CompactPlaybackActions
import app.campfire.sessions.ui.playback.expanded.composables.DefaultThumbSize
import app.campfire.sessions.ui.playback.expanded.composables.ExpandedItemImage
import app.campfire.sessions.ui.playback.expanded.composables.ExpandedPlaybackTopBar
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackActionSize
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackActions
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackActionsFit
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackErrorText
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackQueueSwitcher
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackSeekBar
import app.campfire.sessions.ui.playback.expanded.composables.PlayerCloseButton
import app.campfire.sessions.ui.playback.expanded.composables.PlayerGlassBackdrop
import app.campfire.sessions.ui.playback.expanded.composables.PlayerRouteAction
import app.campfire.sessions.ui.playback.expanded.composables.SmallThumbSize
import app.campfire.sessions.ui.playback.expanded.composables.TargetSyncContent
import app.campfire.sessions.ui.playback.expanded.composables.playerSystemPageBar
import app.campfire.sessions.ui.playback.expanded.composables.rememberUseCompact
import app.campfire.sessions.ui.player.HostedMiniPlayerAction
import campfire.features.sessions.ui.generated.resources.Res
import campfire.features.sessions.ui.generated.resources.misaligned_chapters_error_message
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.overlay.OverlayHost
import com.slack.circuit.overlay.rememberOverlayHost
import com.slack.circuit.runtime.Navigator
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal val ExpandedVerticalOffsetFactor = 56.dp
internal val ExpandedHorizontalOffsetFactor = 4.dp
internal val ExpandedCornerRadiusFactor = 24.dp
internal val LargeCoverImageSize = 188.dp

internal const val FlingThreshold = 4000f
internal const val TranslationThreshold = 0.75f

/** How long the collapse animation gets to play before the item screen is pushed on top of it. */
internal val ItemNavigationDelay = 350.milliseconds

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun <T> T.ExpandedPlaybackBar(
  navigator: Navigator,
  session: Session?,
  playbackState: PlaybackUiState,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = DefaultNonThemedSheetColor,
  contentColor: Color = DefaultNonThemedContentColor,
) where T : SharedTransitionScope, T : AnimatedVisibilityScope {
  val overlayHost = rememberOverlayHost()
  ContentWithOverlays(
    overlayHost = overlayHost,
    modifier = modifier,
  ) {
    ExpandedPlaybackBar(
      containerColor = containerColor,
      contentColor = contentColor,
      navigator = navigator,
      overlayHost = overlayHost,
      session = session,
      itemValidation = playbackState.validation,
      playerState = playbackState.playerState,
      queueState = playbackState.queueState,
      syncState = playbackState.syncUiState,
      playbackHistoryEnabled = playbackState.playbackHistoryEnabled,
      volumeState = playbackState.volume,
      outputDeviceState = playbackState.outputDevices,
      onClose = onClose,
      sharedTransitionScope = this,
      animatedVisibilityScope = this,
    )
  }
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpandedPlaybackBar(
  navigator: Navigator,
  overlayHost: OverlayHost,

  session: Session?,
  itemValidation: LibraryItemValidation,
  playerState: PlayerUiState,
  queueState: QueueUiState,
  syncState: SyncUiState,
  playbackHistoryEnabled: Boolean,
  volumeState: VolumeUiState?,
  outputDeviceState: OutputDeviceUiState?,

  onClose: () -> Unit,
  sharedTransitionScope: SharedTransitionScope,
  animatedVisibilityScope: AnimatedVisibilityScope,
  modifier: Modifier = Modifier,
  containerColor: Color = DefaultNonThemedSheetColor,
  contentColor: Color = DefaultNonThemedContentColor,
) = with(sharedTransitionScope) {
  val windowSizeClass = LocalWindowSizeClass.current
  val scope = rememberCoroutineScope()

  // Motion Stuff
  var dragOffset by remember { mutableStateOf(0f) }
  val smoothedOffset by animateFloatAsState(dragOffset)
  val easedOffset by remember {
    derivedStateOf {
      val normalized = (smoothedOffset.coerceAtLeast(0f) / 1000f).coerceIn(0f, 1f)
      EaseOutCubic.transform(normalized)
    }
  }

  val actualVerticalOffset = ExpandedVerticalOffsetFactor * easedOffset
  val actualHorizontalOffset = ExpandedHorizontalOffsetFactor * easedOffset
  val actualCornerRadius = if (windowSizeClass.isSupportingPaneEnabled) {
    ExpandedCornerRadiusFactor
  } else {
    ExpandedCornerRadiusFactor * easedOffset
  }

  val isDisposing by remember {
    derivedStateOf { easedOffset > TranslationThreshold }
  }

  // Anything but a resting sheet: dragged, or still springing back after release.
  val isSheetDisplaced by remember {
    derivedStateOf { easedOffset > 0f }
  }

  val hapticFeedback = LocalHapticFeedback.current
  LaunchedEffect(isDisposing) {
    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
  }

  Surface(
    color = containerColor,
    contentColor = contentColor,
    modifier = modifier
      .fillMaxSize()
      .sharedBounds(
        rememberSharedContentState(SharedBounds),
        animatedVisibilityScope = animatedVisibilityScope,
      )
      .draggable(
        state = rememberDraggableState { delta ->
          dragOffset += delta
        },
        orientation = Orientation.Vertical,
        onDragStopped = { velocity ->
          if (easedOffset > TranslationThreshold || velocity > FlingThreshold) onClose()
          dragOffset = 0f
        },
      )
      .fluentIf(windowSizeClass.isSupportingPaneEnabled || windowSizeClass.isLandscapePhone) {
        systemBarsPadding()
      }
      .padding(
        top = actualVerticalOffset,
        start = actualHorizontalOffset,
        end = actualHorizontalOffset,
      ),
    shape = RoundedCornerShape(actualCornerRadius),
    shadowElevation = ShadowElevation,
    tonalElevation = TonalElevation,
  ) {
    PlayerGlassBackdrop(containerColor) {
      Column {
        var showQueue by remember { mutableStateOf(false) }
        val hasQueue = queueState.queue.isNotEmpty()

        val pageBar = playerSystemPageBar()
        if (pageBar != null) {
          SideEffect { pageBar.isPlayerCovered = overlayHost.currentOverlayData != null }
          DisposableEffect(pageBar) {
            onDispose { pageBar.isPlayerCovered = false }
          }
        }
        // With its buttons beside the player and no queue to show, there's nothing left in the bar
        val isTopBarEmpty = pageBar != null && pageBar.placement != SystemPageBarState.Placement.Top && !hasQueue

        ExpandedPlaybackTopBar(
          hasQueue = hasQueue,
          showQueue = showQueue,
          onShowQueueChange = { showQueue = it },
          onClearQueue = { queueState.eventSink(QueueUiEvent.ClearQueue) },
          navigationIcon = { PlayerCloseButton(onClick = onClose, pageBar = pageBar) },
          trailingActions = {
            HostedMiniPlayerAction(onOpened = onClose)
            if (pageBar != null) PlayerRouteAction(pageBar) else CastButton()
          },
          containerColor = containerColor,
          windowInsets = if (windowSizeClass.isSupportingPaneEnabled) {
            WindowInsets(0.dp)
          } else {
            TopAppBarDefaults.windowInsets
          },
          queueButtonSize = ButtonDefaults.ExtraSmallContainerHeight,
          expandedHeight = when {
            isTopBarEmpty -> 0.dp
            pageBar != null -> pageBar.topHeight
            else -> TopAppBarDefaults.TopAppBarExpandedHeight
          },
        )

        PlaybackQueueSwitcher(
          showQueue = showQueue && hasQueue,
          queueState = queueState,
          onQueueItemChosen = { showQueue = false },
          modifier = Modifier.weight(1f),
        ) {
          ExpandedPlaybackContent(
            overlayHost = overlayHost,
            session = session,
            playerState = playerState,
            syncState = syncState,
            itemValidation = itemValidation,
            playbackHistoryEnabled = playbackHistoryEnabled,
            volumeState = volumeState,
            outputDeviceState = outputDeviceState,
            onItemClick = { clicked ->
              scope.launch {
                onClose()
                delay(ItemNavigationDelay)
                navigator.goTo(
                  LibraryItemScreen(
                    libraryItemId = clicked.libraryItem.id,
                    episodeId = clicked.episodeId,
                  ),
                )
              }
            },
            animatedVisibilityScope = animatedVisibilityScope,
            modifier = Modifier.fillMaxSize(),
            freezeActionsLayout = isSheetDisplaced,
          )
        }

        Spacer(Modifier.navigationBarsPadding())
      }
    }
  }
}

/**
 * The tall player body: cover, titles, seek bar, transport, and the tool row. Shared with the
 * dedicated player, so it takes no chrome of its own — the caller owns the surface, top bar and
 * insets. [onItemClick] receives the session whose cover was tapped.
 */
@Composable
internal fun SharedTransitionScope.ExpandedPlaybackContent(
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
  compactActionsThreshold: Float = CompactActionsCoverThreshold,
  /** Holds the current actions layout; see [rememberUseCompact]. */
  freezeActionsLayout: Boolean = false,
) {
  // Stable across ticks, unlike playerState; callbacks capturing it keep their identity
  val playerEvents = playerState.eventSink

  // On the closed iPhone Duo the clock and buttons run down one side, and only the cover has to keep
  // clear of them. It lines up with the titles and controls on the other.
  val isBesideBar = playerSystemPageBar()?.placement == SystemPageBarState.Placement.End
  val titleAlignment = if (isBesideBar) Alignment.Start else Alignment.CenterHorizontally
  val titleTextAlign = if (isBesideBar) TextAlign.Start else TextAlign.Center

  val actionsFit = remember { PlaybackActionsFit() }
  val useCompactActions = actionsFit.rememberUseCompact(
    threshold = compactActionsThreshold,
    frozen = freezeActionsLayout,
  )

  Column(
    modifier = modifier,
  ) {
    Column(
      Modifier.weight(1f),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          contentAlignment = if (isBesideBar) Alignment.CenterStart else Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .fluentIf(isBesideBar) { windowInsetsPadding(SystemSideInsets) }
            .padding(horizontal = 24.dp)
            .then(actionsFit.coverSlotModifier),
        ) {
          ExpandedItemImage(
            currentMetadata = playerState.metadata,
            runningTimer = playerState.timer,
            session = session,
            animatedVisibilityScope = animatedVisibilityScope,
            size = Dp.Unspecified,
            modifier = Modifier
              .aspectRatio(1f)
              .clickable {
                session?.let(onItemClick)
              },
          )
        }

        Spacer(Modifier.height(16.dp))

        // Chapter Title
        MarqueeText(
          text = playerState.metadata.title ?: session?.title ?: Session.TITLE_PLACEHOLDER,
          scrollEnabled = playerState.scrollingTitlesEnabled,
          textAlign = titleTextAlign,
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.SemiBold,
          fontFamily = PaytoneOneFontFamily,
          autoSize = TextAutoSize.StepBased(
            minFontSize = 18.sp,
            maxFontSize = 28.sp,
          ),
          modifier = Modifier
            .align(titleAlignment)
            .padding(horizontal = 24.dp),
        )

        // Book Title
        MarqueeText(
          text = session?.libraryItem?.media?.metadata?.title ?: "",
          scrollEnabled = playerState.scrollingTitlesEnabled,
          textAlign = titleTextAlign,
          style = MaterialTheme.typography.titleMedium,
          autoSize = TextAutoSize.StepBased(
            minFontSize = 14.sp,
            maxFontSize = 16.sp,
          ),
          modifier = Modifier
            .align(titleAlignment)
            .padding(horizontal = 24.dp)
            .alpha(50f),
        )

        // Book time progress
        if (playerState.bookTimeEnabled && session?.episodeId == null) {
          Spacer(Modifier.height(8.dp))
          BookTimeProgressIndicator(session, playerState)
          Spacer(Modifier.height(4.dp))
        }

        if (itemValidation is LibraryItemValidation.Error.InvalidChapters) {
          Spacer(Modifier.height(4.dp))
          Text(
            text = stringResource(Res.string.misaligned_chapters_error_message),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            fontStyle = FontStyle.Italic,
            modifier = Modifier
              .align(Alignment.CenterHorizontally)
              .padding(horizontal = 64.dp),
          )
        }

        if (playerState.error != null) {
          Spacer(Modifier.height(4.dp))
          PlaybackErrorText(
            error = playerState.error,
            modifier = Modifier
              .align(Alignment.CenterHorizontally)
              .padding(horizontal = 64.dp),
          )
        }

        Spacer(Modifier.height(16.dp))
      }

      syncState.availableSync?.let { sync ->
        AvailableSyncButton(
          currentTime = sync.currentTime,
          targetTime = sync.targetTime,
          syncTimeInMillis = sync.syncTimeInMillis,
          targetContent = {
            sync.targetChapterTitle?.let { title ->
              TargetSyncContent(title)
            }
          },
          onClick = {
            syncState.eventSink(SyncUiEvent.Sync)
          },
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(
              horizontal = 16.dp,
              vertical = 8.dp,
            ),
        )
      }

      val interactionSource = remember { MutableInteractionSource() }
      val isPressed by interactionSource.collectIsPressedAsState()
      val isDragged by interactionSource.collectIsDraggedAsState()
      val isInteracting = isPressed || isDragged

      PlaybackSeekBar(
        state = playerState.state,
        currentTime = playerState.time,
        currentDuration = playerState.duration,
        playbackSpeed = playerState.speed,
        onSeek = { percent ->
          playerEvents(PlayerUiEvent.Seek.Percent(percent))
        },
        interactionSource = interactionSource,
        waveEnabled = playerState.wavySliderEnabled,
        thumbSize = if (playerState.bookTimeEnabled) {
          SmallThumbSize
        } else {
          DefaultThumbSize
        },
      )

      Spacer(Modifier.height(16.dp))

      Box(actionsFit.actionsModifier(compact = useCompactActions)) {
        if (useCompactActions) {
          CompactPlaybackActions(
            state = playerState.state,
            isInteracting = isInteracting,
            onSkipPreviousClick = {
              playerEvents(PlayerUiEvent.PreviousClick)
            },
            onRewindClick = {
              playerEvents(PlayerUiEvent.RewindClick)
            },
            onPlayPauseClick = {
              playerEvents(PlayerUiEvent.PlayPauseClick)
            },
            onForwardClick = {
              playerEvents(PlayerUiEvent.FastForwardClick)
            },
            onSkipNextClick = {
              playerEvents(PlayerUiEvent.NextClick)
            },
            size = PlaybackActionSize.compact(),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 24.dp),
          )
        } else {
          PlaybackActions(
            state = playerState.state,
            isInteracting = isInteracting,
            onSkipPreviousClick = {
              playerEvents(PlayerUiEvent.PreviousClick)
            },
            onRewindClick = {
              playerEvents(PlayerUiEvent.RewindClick)
            },
            onPlayPauseClick = {
              playerEvents(PlayerUiEvent.PlayPauseClick)
            },
            onForwardClick = {
              playerEvents(PlayerUiEvent.FastForwardClick)
            },
            onSkipNextClick = {
              playerEvents(PlayerUiEvent.NextClick)
            },
          )
        }
      }
    }

    Spacer(Modifier.height(8.dp))

    val actions = rememberPlaybackOptionActions(
      overlayHost = overlayHost,
      session = session,
      playerState = playerState,
    )
    ActionRow(
      onBookmarksClick = actions.onBookmarksClick,
      speedContent = actions.speedContent,
      timerContent = actions.timerContent,
      volumeContent = volumeState?.let { { VolumeControl(state = it) } },
      outputDeviceContent = outputDeviceState?.let { { OutputDeviceControl(state = it) } },
      onEqualizerClick = actions.onEqualizerClick,
      showEqualizer = playerState.equalizer !is EqualizerState.Unsupported,
      onChapterListClick = actions.onChapterListClick,
      showChapters = session?.episodeId == null,
      onDescriptionClick = actions.onDescriptionClick,
      showDescription = session?.episodeId != null,
      onHistoryClick = actions.onHistoryClick,
      showHistory = playbackHistoryEnabled,
      modifier = Modifier.height(72.dp),
    )
  }
}
