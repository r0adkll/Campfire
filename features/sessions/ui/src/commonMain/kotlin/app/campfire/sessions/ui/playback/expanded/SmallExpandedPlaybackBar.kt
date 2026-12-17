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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.rememberUpdatedState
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
import app.campfire.common.compose.layout.isLandscapePhone
import app.campfire.common.compose.layout.isSupportingPaneEnabled
import app.campfire.common.compose.theme.PaytoneOneFontFamily
import app.campfire.common.compose.widgets.MarqueeText
import app.campfire.core.extensions.fluentIf
import app.campfire.core.model.Session
import app.campfire.libraries.api.LibraryItemValidation
import app.campfire.libraries.api.screen.LibraryItemScreen
import app.campfire.sessions.ui.composables.OutputDeviceControl
import app.campfire.sessions.ui.composables.PlaybackSpeedAction
import app.campfire.sessions.ui.composables.RunningTimerAction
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
import app.campfire.sessions.ui.playback.expanded.composables.ActionColumn
import app.campfire.sessions.ui.playback.expanded.composables.AvailableSyncButton
import app.campfire.sessions.ui.playback.expanded.composables.BookTimeProgressIndicator
import app.campfire.sessions.ui.playback.expanded.composables.ExpandedItemImage
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackActions
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackErrorText
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackQueueSwitcher
import app.campfire.sessions.ui.playback.expanded.composables.PlaybackSeekBar
import app.campfire.sessions.ui.playback.expanded.composables.PlayerGlassBackdrop
import app.campfire.sessions.ui.playback.expanded.composables.PlayerSheetTopBar
import app.campfire.sessions.ui.playback.expanded.composables.TargetSyncContent
import app.campfire.sessions.ui.sheets.bookmarks.BookmarkResult
import app.campfire.sessions.ui.sheets.bookmarks.showBookmarksBottomSheet
import app.campfire.sessions.ui.sheets.chapters.ChapterResult
import app.campfire.sessions.ui.sheets.chapters.showChapterBottomSheet
import app.campfire.sessions.ui.sheets.description.showEpisodeDescriptionBottomSheet
import app.campfire.sessions.ui.sheets.equalizer.showEqualizerBottomSheet
import app.campfire.sessions.ui.sheets.history.PlaybackHistoryInput
import app.campfire.sessions.ui.sheets.history.PlaybackHistoryResult
import app.campfire.sessions.ui.sheets.history.jumpPosition
import app.campfire.sessions.ui.sheets.history.showPlaybackHistoryBottomSheet
import app.campfire.sessions.ui.sheets.sleeptimer.TimerResult
import app.campfire.sessions.ui.sheets.sleeptimer.showSleepTimerBottomSheet
import app.campfire.sessions.ui.sheets.speed.showPlaybackSpeedBottomSheet
import app.campfire.sessions.ui.sheets.tracks.AudioTrackResult
import app.campfire.sessions.ui.sheets.tracks.showAudioTrackBottomSheet
import campfire.features.sessions.ui.generated.resources.Res
import campfire.features.sessions.ui.generated.resources.misaligned_chapters_error_message
import com.slack.circuit.overlay.LocalOverlayHost
import com.slack.circuit.overlay.OverlayHost
import com.slack.circuit.runtime.Navigator
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun <T> T.SmallExpandedPlaybackBar(
  navigator: Navigator,
  session: Session?,
  playbackState: PlaybackUiState,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = DefaultNonThemedSheetColor,
  contentColor: Color = DefaultNonThemedContentColor,
) where T : SharedTransitionScope, T : AnimatedVisibilityScope {
  // This player is capped at 700dp and pinned to a corner, so hosting its own overlays would trap
  // its sheets inside that card -- half a screen wide, ending in mid-air. The root host spans the
  // window and draws above the player, so a sheet fills the screen from the trailing edge the way
  // a bottom sheet fills it from the bottom.
  //
  // A player docked into a region keeps its own host instead: there, staying inside the region is
  // the whole point, or a sheet would span the hinge. See DedicatedPlayer.
  SmallExpandedPlaybackBar(
    containerColor = containerColor,
    contentColor = contentColor,
    navigator = navigator,
    overlayHost = LocalOverlayHost.current,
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
    modifier = modifier,
  )
}

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SmallExpandedPlaybackBar(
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
  val actualCornerRadius = if (!fillsWindow && windowSizeClass.isSupportingPaneEnabled) {
    ExpandedCornerRadiusFactor
  } else {
    ExpandedCornerRadiusFactor * easedOffset
  }

  val isDisposing by remember {
    derivedStateOf { easedOffset > TranslationThreshold }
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
      .fluentIf(windowSizeClass.isSupportingPaneEnabled && !windowSizeClass.isLandscapePhone) {
        systemBarsPadding()
          .padding(top = 32.dp)
      }
      .fluentIf(!fillsWindow && windowSizeClass.isLandscapePhone) {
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
      Column(
        Modifier.windowInsetsPadding(
          if (fillsWindow) {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
          } else {
            WindowInsets(0.dp)
          },
        ),
      ) {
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
          SmallExpandedPlaybackContent(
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
          )
        }
      }
    }
  }
}

/**
 * The landscape-phone player body: cover and titles on the left, transport and seek bar in the
 * middle, tools down the right. The caller owns the surface, top bar and insets.
 */
@Composable
private fun SharedTransitionScope.SmallExpandedPlaybackContent(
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
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isDragged by interactionSource.collectIsDraggedAsState()
  val isInteracting = isPressed || isDragged

  // BoxWithConstraints composes its content while measuring, so content that captured the player
  // state directly would be a new lambda on every position tick, re-measuring this region and
  // composing it again inside the measure pass. Reading the ticking values through State keeps
  // the lambda the same, so a tick only recomposes what reads them.
  val latestSession by rememberUpdatedState(session)
  val latestPlayerState by rememberUpdatedState(playerState)
  BoxWithConstraints(modifier) {
    // The cover column stacks a square cover over the whole-book readout, and on the shortest
    // regions the two together do not fit — the readout ran off the bottom edge. It gives way
    // first, the same trade the wide layout makes, rather than the cover shrinking to nothing.
    val showBookTime = latestPlayerState.bookTimeEnabled && maxHeight >= BookTimeMinHeight

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(),
    ) {
      this@SmallExpandedPlaybackContent.ItemMetadata(
        playerState = latestPlayerState,
        session = latestSession,
        itemValidation = itemValidation,
        animatedVisibilityScope = animatedVisibilityScope,
        onItemClick = onItemClick,
        showBookTime = showBookTime,
        modifier = Modifier
          .fillMaxHeight()
          .weight(1f),
      )

      ItemActions(
        session = latestSession,
        playerState = latestPlayerState,
        syncState = syncState,
        isInteracting = isInteracting,
        interactionSource = interactionSource,
        modifier = Modifier
          .fillMaxHeight()
          .weight(1.2f),
      )

      PlaybackOptionsColumn(
        overlayHost = overlayHost,
        session = latestSession,
        playerState = latestPlayerState,
        playbackHistoryEnabled = playbackHistoryEnabled,
        volumeState = volumeState,
        outputDeviceState = outputDeviceState,
        modifier = Modifier.padding(bottom = 16.dp),
      )
    }
  }
}

/** The cover, titles and chapter warning down the left of the wide layouts. */
@Composable
internal fun SharedTransitionScope.ItemMetadata(
  playerState: PlayerUiState,
  session: Session?,
  itemValidation: LibraryItemValidation,
  animatedVisibilityScope: AnimatedVisibilityScope,
  onItemClick: (Session) -> Unit,
  modifier: Modifier = Modifier,
  /** Whether the whole-book time-left readout sits above the seek bar; off where height is short. */
  showBookTime: Boolean = true,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    ExpandedItemImage(
      currentMetadata = playerState.metadata,
      runningTimer = playerState.timer,
      session = session,
      animatedVisibilityScope = animatedVisibilityScope,
      size = Dp.Unspecified,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier
        .weight(1f)
        .padding(horizontal = 16.dp)
        .aspectRatio(1f)
        .clickable {
          session?.let(onItemClick)
        },
    )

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

    if (showBookTime && playerState.bookTimeEnabled && session?.episodeId == null) {
      Spacer(Modifier.height(8.dp))
      BookTimeProgressIndicator(session, playerState)
      Spacer(Modifier.height(8.dp))
    } else {
      Spacer(Modifier.height(16.dp))
    }
  }
}

/**
 * Error and sync notices, the transport, the book-time readout and the seek bar, stacked and
 * centred. [buttonSize] scales the transport; the play button's extra width scales with it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ItemActions(
  session: Session?,
  playerState: PlayerUiState,
  syncState: SyncUiState,
  isInteracting: Boolean,
  interactionSource: MutableInteractionSource,
  modifier: Modifier = Modifier,
  buttonSize: Dp = SmallTransportButtonSize,
) {
  // Stable across ticks, unlike playerState; callbacks capturing it keep their identity
  val playerEvents = playerState.eventSink
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.Center,
  ) {
    MarqueeText(
      text = playerState.metadata.title ?: session?.title ?: Session.TITLE_PLACEHOLDER,
      scrollEnabled = playerState.scrollingTitlesEnabled,
      textAlign = TextAlign.Center,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.SemiBold,
      fontFamily = PaytoneOneFontFamily,
      autoSize = TextAutoSize.StepBased(
        minFontSize = 18.sp,
        maxFontSize = 22.sp,
      ),
      modifier = Modifier
        .align(Alignment.CenterHorizontally)
        .padding(horizontal = 16.dp),
    )

    MarqueeText(
      text = session?.libraryItem?.media?.metadata?.title ?: "",
      scrollEnabled = playerState.scrollingTitlesEnabled,
      textAlign = TextAlign.Center,
      style = MaterialTheme.typography.titleSmall,
      autoSize = TextAutoSize.StepBased(
        minFontSize = 12.sp,
        maxFontSize = 16.sp,
      ),
      modifier = Modifier
        .align(Alignment.CenterHorizontally)
        .padding(horizontal = 16.dp)
        .alpha(50f),
    )

    Spacer(Modifier.height(16.dp))

    if (playerState.error != null) {
      PlaybackErrorText(
        error = playerState.error,
        modifier = Modifier
          .align(Alignment.CenterHorizontally)
          .padding(horizontal = 64.dp),
      )
      Spacer(Modifier.height(4.dp))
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

    PlaybackActions(
      state = playerState.state,
      isInteracting = isInteracting,
      buttonSize = buttonSize,
      buttonShape = MaterialTheme.shapes.largeIncreased,
      playButtonExtraWidth = buttonSize * PlayButtonExtraWidthFraction,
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

    Spacer(Modifier.height(8.dp))

    PlaybackSeekBar(
      state = playerState.state,
      currentTime = playerState.time,
      currentDuration = playerState.duration,
      playbackSpeed = playerState.speed,
      onSeek = { percent ->
        playerEvents(PlayerUiEvent.Seek.Percent(percent))
      },
      interactionSource = interactionSource,
    )
  }
}

@Composable
private fun PlaybackOptionsColumn(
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
  ActionColumn(
    onBookmarksClick = actions.onBookmarksClick,
    speedContent = actions.speedContent,
    timerContent = actions.timerContent,
    // Both slots are null wherever there is nothing to put in them — the presenter leaves them
    // that way on Android and iOS, which have no app-level volume and no device routing. A
    // desktop window short enough to land on this layout does get them.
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
    modifier = modifier,
  )
}

/**
 * The tool actions' behaviour — each opens its sheet over [OverlayHost] and feeds the result back
 * into the player — separated from their arrangement, so the column down the side of a landscape
 * phone and the one down the side of the dedicated player wire up identically.
 */
internal class PlaybackOptionActions(
  val onBookmarksClick: () -> Unit,
  val speedContent: @Composable () -> Unit,
  val timerContent: @Composable () -> Unit,
  val onEqualizerClick: () -> Unit,
  val onChapterListClick: () -> Unit,
  val onDescriptionClick: () -> Unit,
  val onHistoryClick: () -> Unit,
)

@Composable
internal fun rememberPlaybackOptionActions(
  overlayHost: OverlayHost,
  session: Session?,
  playerState: PlayerUiState,
): PlaybackOptionActions {
  val scope = rememberCoroutineScope()
  return PlaybackOptionActions(
    onBookmarksClick = {
      scope.launch {
        when (val result = overlayHost.showBookmarksBottomSheet(session!!.libraryItem.id)) {
          is BookmarkResult.Selected -> {
            playerState.eventSink(PlayerUiEvent.BookmarkSelected(result.bookmark))
          }

          BookmarkResult.None -> Unit
        }
      }
    },
    speedContent = {
      PlaybackSpeedAction(
        playbackSpeed = playerState.speed,
        onClick = {
          scope.launch {
            overlayHost.showPlaybackSpeedBottomSheet(session!!.libraryItem.id, playerState.speed)
          }
        },
      )
    },
    timerContent = {
      RunningTimerAction(
        runningTimer = playerState.timer,
        currentTime = playerState.time,
        currentDuration = playerState.duration,
        playbackSpeed = playerState.speed,
        onClick = {
          scope.launch {
            when (val result = overlayHost.showSleepTimerBottomSheet(playerState.timer)) {
              is TimerResult.Selected -> {
                playerState.eventSink(PlayerUiEvent.TimerSelected(result.timer))
              }

              TimerResult.Cleared -> {
                playerState.eventSink(PlayerUiEvent.ClearTimer)
              }

              else -> Unit
            }
          }
        },
      )
    },
    onEqualizerClick = {
      scope.launch {
        overlayHost.showEqualizerBottomSheet(session!!.libraryItem.id)
      }
    },
    onChapterListClick = {
      if (session!!.libraryItem.media.chapters.isNotEmpty()) {
        scope.launch {
          val result = overlayHost.showChapterBottomSheet(
            chapters = session.libraryItem.media.chapters,
            currentChapter = session.chapterAt(playerState.bookTime),
            playbackSpeed = playerState.speed,
          )
          if (result is ChapterResult.Selected) {
            playerState.eventSink(PlayerUiEvent.ChapterSelected(result.chapter))
          }
        }
      } else if (session.libraryItem.media.tracks.isNotEmpty()) {
        scope.launch {
          val result = overlayHost.showAudioTrackBottomSheet(
            audioTracks = session.libraryItem.media.tracks,
            currentAudioTrack = session.audioTrackAt(playerState.bookTime),
            playbackSpeed = playerState.speed,
          )
          if (result is AudioTrackResult.Selected) {
            playerState.eventSink(PlayerUiEvent.AudioTrackSelected(result.audioTrack))
          }
        }
      }
    },
    onDescriptionClick = {
      val episode = session?.episode ?: return@PlaybackOptionActions
      scope.launch {
        overlayHost.showEpisodeDescriptionBottomSheet(
          episode = episode,
          onSeek = { duration ->
            playerState.eventSink(PlayerUiEvent.Seek.Position(duration))
          },
        )
      }
    },
    onHistoryClick = {
      scope.launch {
        val current = session ?: return@launch
        // A podcast keeps its history per episode, so just the playing one's is shown and cleared
        val result = overlayHost.showPlaybackHistoryBottomSheet(
          PlaybackHistoryInput(current.libraryItem.id, current.episodeId),
        )
        if (result is PlaybackHistoryResult.Selected) {
          playerState.eventSink(PlayerUiEvent.Seek.Position(result.action.jumpPosition))
        }
      }
    },
  )
}

/** The landscape-phone transport size; also the floor for the wide layout's scaled one. */
internal val SmallTransportButtonSize = 72.dp

/**
 * The shortest body that still gets the whole-book readout under the cover. Below it the readout
 * is dropped rather than left to run off the bottom edge, which is what it did on the shortest
 * phones this layout now covers — a 360dp-tall window clipped it, 384dp cleared it with room to
 * spare. Calibrated by `SmallExpandedPlaybackBarRenderTest`.
 */
private val BookTimeMinHeight = 320.dp

/** How much wider than tall the play button is, at any transport size. */
private const val PlayButtonExtraWidthFraction = 0.28f
