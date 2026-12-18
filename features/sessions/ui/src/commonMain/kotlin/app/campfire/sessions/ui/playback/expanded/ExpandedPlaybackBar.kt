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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import app.campfire.common.compose.LocalWindowSizeClass
import app.campfire.common.compose.SystemSideInsets
import app.campfire.common.compose.layout.isLandscapePhone
import app.campfire.common.compose.layout.isSupportingPaneEnabled
import app.campfire.common.compose.layout.isWidthAtLeastExpanded
import app.campfire.common.compose.layout.isWidthAtLeastMedium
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
import app.campfire.sessions.ui.playback.LocalPlayerFillsWindow
import app.campfire.sessions.ui.playback.OutputDeviceUiState
import app.campfire.sessions.ui.playback.PlaybackUiState
import app.campfire.sessions.ui.playback.PlayerUiEvent
import app.campfire.sessions.ui.playback.PlayerUiState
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
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackActionSize
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackActions
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackActionsFit
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackErrorText
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackQueueSwitcher
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackSeekBar
import app.campfire.sessions.ui.playback.expanded.composables.PlayerGlassBackdrop
import app.campfire.sessions.ui.playback.expanded.composables.PlayerSheetTopBar
import app.campfire.sessions.ui.playback.expanded.composables.SmallThumbSize
import app.campfire.sessions.ui.playback.expanded.composables.TargetSyncContent
import app.campfire.sessions.ui.playback.expanded.composables.playerSystemPageBar
import app.campfire.sessions.ui.playback.expanded.composables.rememberUseCompact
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
  val fillsWindow = LocalPlayerFillsWindow.current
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
  val isFloating = !fillsWindow && windowSizeClass.isSupportingPaneEnabled
  val actualCornerRadius = if (isFloating) {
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
      .fluentIf(isFloating) {
        // A window over the app, no bigger than a phone's player. Short of room it's the cover,
        // the one part of the player sized by what's left over, that gives way first.
        systemBarsPadding()
          .padding(FloatingWindowMargin)
          .wrapContentSize(Alignment.BottomStart)
          .widthIn(max = FloatingWindowWidth)
          .heightIn(max = FloatingWindowMaxHeight)
          .fillMaxSize()
      }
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
      .fluentIf(!fillsWindow && (windowSizeClass.isSupportingPaneEnabled || windowSizeClass.isLandscapePhone)) {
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

        PlayerSheetTopBar(
          overlayHost = overlayHost,
          queueState = queueState,
          showQueue = showQueue,
          onShowQueueChange = { showQueue = it },
          onClose = onClose,
          containerColor = containerColor,
        )

        PlaybackQueueSwitcher(
          showQueue = showQueue && hasQueue,
          queueState = queueState,
          onQueueItemChosen = { showQueue = false },
          modifier = Modifier.weight(1f),
        ) {
          val onItemClick: (Session) -> Unit = { clicked ->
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
          }
          if (fillsWindow && windowSizeClass.isWidthAtLeastExpanded) {
            SideBySidePlaybackContent(
              overlayHost = overlayHost,
              session = session,
              playerState = playerState,
              syncState = syncState,
              itemValidation = itemValidation,
              playbackHistoryEnabled = playbackHistoryEnabled,
              volumeState = volumeState,
              outputDeviceState = outputDeviceState,
              onItemClick = onItemClick,
              animatedVisibilityScope = animatedVisibilityScope,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            ExpandedPlaybackContent(
              overlayHost = overlayHost,
              session = session,
              playerState = playerState,
              syncState = syncState,
              itemValidation = itemValidation,
              playbackHistoryEnabled = playbackHistoryEnabled,
              volumeState = volumeState,
              outputDeviceState = outputDeviceState,
              onItemClick = onItemClick,
              animatedVisibilityScope = animatedVisibilityScope,
              modifier = Modifier.fillMaxSize(),
              freezeActionsLayout = isSheetDisplaced,
            )
          }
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
  // On the closed iPhone Duo the clock and buttons run down one side, and only the cover has to keep
  // clear of them. It lines up with the titles and controls on the other.
  val isBesideBar = playerSystemPageBar()?.placement == SystemPageBarState.Placement.End
  val titleAlignment = if (isBesideBar) Alignment.Start else Alignment.CenterHorizontally

  // The open iPhone Duo held upright has more width than the player needs
  val isRoomy = LocalPlayerFillsWindow.current && LocalWindowSizeClass.current.isWidthAtLeastMedium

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
              .widthIn(max = if (isRoomy) 430.dp else Dp.Unspecified)
              .aspectRatio(1f)
              .clickable {
                session?.let(onItemClick)
              },
          )
        }

        Spacer(Modifier.height(16.dp))

        PlaybackTitles(
          session = session,
          playerState = playerState,
          itemValidation = itemValidation,
          alignment = titleAlignment,
        )

        Spacer(Modifier.height(16.dp))
      }

      Column(
        Modifier
          .align(Alignment.CenterHorizontally)
          .fluentIf(isRoomy) { widthIn(max = ControlsMaxWidth) },
      ) {
        PlaybackControls(
          playerState = playerState,
          syncState = syncState,
          useCompactActions = useCompactActions,
          actionsModifier = actionsFit.actionsModifier(compact = useCompactActions),
        )
      }
    }

    Spacer(Modifier.height(8.dp))

    PlaybackTools(
      overlayHost = overlayHost,
      session = session,
      playerState = playerState,
      playbackHistoryEnabled = playbackHistoryEnabled,
      volumeState = volumeState,
      outputDeviceState = outputDeviceState,
      modifier = Modifier
        .align(Alignment.CenterHorizontally)
        .fluentIf(isRoomy) { widthIn(max = ControlsMaxWidth) },
    )
  }
}

/** The chapter and book titles, with whatever there is to say about the book under them. */
@Composable
internal fun ColumnScope.PlaybackTitles(
  session: Session?,
  playerState: PlayerUiState,
  itemValidation: LibraryItemValidation,
  alignment: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
  val textAlign = if (alignment == Alignment.Start) TextAlign.Start else TextAlign.Center

  // Chapter Title
  MarqueeText(
    text = playerState.metadata.title ?: session?.title ?: Session.TITLE_PLACEHOLDER,
    scrollEnabled = playerState.scrollingTitlesEnabled,
    textAlign = textAlign,
    style = MaterialTheme.typography.headlineMedium,
    fontWeight = FontWeight.SemiBold,
    fontFamily = PaytoneOneFontFamily,
    autoSize = TextAutoSize.StepBased(
      minFontSize = 18.sp,
      maxFontSize = 28.sp,
    ),
    modifier = Modifier
      .align(alignment)
      .padding(horizontal = 24.dp),
  )

  // Book Title
  MarqueeText(
    text = session?.libraryItem?.media?.metadata?.title ?: "",
    scrollEnabled = playerState.scrollingTitlesEnabled,
    textAlign = textAlign,
    style = MaterialTheme.typography.titleMedium,
    autoSize = TextAutoSize.StepBased(
      minFontSize = 14.sp,
      maxFontSize = 16.sp,
    ),
    modifier = Modifier
      .align(alignment)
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
}

/** The progress bar and the transport, under an offer to sync when there's progress to catch up on. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ColumnScope.PlaybackControls(
  playerState: PlayerUiState,
  syncState: SyncUiState,
  useCompactActions: Boolean,
  actionsModifier: Modifier = Modifier,
) {
  // Stable across ticks, unlike playerState; callbacks capturing it keep their identity
  val playerEvents = playerState.eventSink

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

  Box(actionsModifier) {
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

/** The row of things to do with what's playing. */
@Composable
internal fun PlaybackTools(
  overlayHost: OverlayHost,
  session: Session?,
  playerState: PlayerUiState,
  playbackHistoryEnabled: Boolean,
  volumeState: VolumeUiState?,
  outputDeviceState: OutputDeviceUiState?,
  modifier: Modifier = Modifier,
) {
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
    modifier = modifier.height(72.dp),
  )
}

private val FloatingWindowWidth = 460.dp
private val FloatingWindowMaxHeight = 770.dp
private val FloatingWindowMargin = 8.dp
