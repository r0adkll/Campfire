// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.expanded.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.campfire.audioplayer.ui.cast.CastButton
import app.campfire.audioplayer.ui.cast.LocalAudioRoutePicker
import app.campfire.common.compose.LocalWindowSizeClass
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.PlatformIcon
import app.campfire.common.compose.icons.rounded.Cast
import app.campfire.common.compose.icons.rounded.DeleteSweep
import app.campfire.common.compose.icons.rounded.KeyboardArrowDown
import app.campfire.common.compose.icons.rounded.QueueMusic
import app.campfire.common.compose.layout.isSupportingPaneEnabled
import app.campfire.common.compose.widgets.IconButtonTooltip
import app.campfire.common.compose.widgets.pagebar.LocalSystemPageBarState
import app.campfire.common.compose.widgets.pagebar.PageAction
import app.campfire.common.compose.widgets.pagebar.PageMenuItem
import app.campfire.common.compose.widgets.pagebar.SystemPageActions
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState
import app.campfire.common.compose.widgets.pagebar.SystemPageNavigation
import app.campfire.sessions.ui.playback.LocalPlayerFillsWindow
import app.campfire.sessions.ui.playback.QueueUiEvent
import app.campfire.sessions.ui.playback.QueueUiState
import app.campfire.sessions.ui.player.HostedMiniPlayerAction
import campfire.features.sessions.ui.generated.resources.Res
import campfire.features.sessions.ui.generated.resources.action_clear_queue_short
import campfire.features.sessions.ui.generated.resources.action_close
import campfire.features.sessions.ui.generated.resources.action_queue
import com.slack.circuit.overlay.OverlayHost
import org.jetbrains.compose.resources.stringResource

/**
 * The app bar across the top of every expanded player: a queue toggle as the title once there
 * is a queue, [navigationIcon] at the start, and either the clear-queue confirmation (while the
 * queue is showing) or [trailingActions] at the end.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExpandedPlaybackTopBar(
  hasQueue: Boolean,
  showQueue: Boolean,
  onShowQueueChange: (Boolean) -> Unit,
  onClearQueue: () -> Unit,
  navigationIcon: @Composable () -> Unit,
  containerColor: Color,
  windowInsets: WindowInsets,
  modifier: Modifier = Modifier,
  contentColor: Color = MaterialTheme.colorScheme.contentColorFor(containerColor),
  queueButtonSize: Dp = ButtonDefaults.MinHeight,
  expandedHeight: Dp = TopAppBarDefaults.TopAppBarExpandedHeight,
  trailingActions: @Composable RowScope.() -> Unit = { CastButton() },
) {
  TopAppBar(
    title = {
      AnimatedVisibility(
        visible = hasQueue,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        QueueButton(
          checked = showQueue,
          onCheckedChange = onShowQueueChange,
          buttonSize = queueButtonSize,
        )
      }
    },
    navigationIcon = navigationIcon,
    actions = {
      AnimatedContent(
        targetState = hasQueue && showQueue,
      ) { isQueueVisible ->
        Row(
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = if (isQueueVisible) 8.dp else 0.dp),
        ) {
          if (isQueueVisible) {
            ClearQueueButton(onConfirmClick = onClearQueue)
          } else {
            trailingActions()
          }
        }
      }
    },
    colors = TopAppBarDefaults.topAppBarColors(
      containerColor = containerColor,
      navigationIconContentColor = contentColor,
      actionIconContentColor = contentColor,
    ),
    expandedHeight = expandedHeight,
    windowInsets = windowInsets,
    modifier = modifier,
  )
}

/**
 * The top bar turned on its side for the wide, short player: [navigationIcon] at the top, the
 * queue toggle (icon-only, and its clear-queue confirmation, while the queue is showing) beneath,
 * and [trailingActions] pinned at the bottom. Such a region has width to spare and no height, so
 * the chrome takes a strip off the leading edge rather than off the top.
 *
 * The clear-queue confirmation expands sideways; its slot keeps the rail's width and lets the
 * confirmation overflow across the content rather than pushing it.
 */
@Composable
internal fun ExpandedPlaybackRail(
  hasQueue: Boolean,
  showQueue: Boolean,
  onShowQueueChange: (Boolean) -> Unit,
  onClearQueue: () -> Unit,
  navigationIcon: @Composable () -> Unit,
  contentColor: Color,
  modifier: Modifier = Modifier,
  trailingActions: @Composable () -> Unit = { CastButton() },
) {
  CompositionLocalProvider(LocalContentColor provides contentColor) {
    Column(
      modifier = modifier
        .fillMaxHeight()
        .width(RailWidth)
        .padding(vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      navigationIcon()

      if (hasQueue) {
        val queueLabel = stringResource(Res.string.action_queue)
        IconButtonTooltip(text = queueLabel) {
          IconToggleButton(
            checked = showQueue,
            onCheckedChange = onShowQueueChange,
          ) {
            PlatformIcon(CampfireIcons.Rounded.QueueMusic, contentDescription = queueLabel)
          }
        }
      }

      if (hasQueue && showQueue) {
        ClearQueueButton(
          onConfirmClick = onClearQueue,
          modifier = Modifier
            .requiredWidth(RailWidth)
            .wrapContentWidth(align = Alignment.Start, unbounded = true),
        )
      }

      Spacer(Modifier.weight(1f))

      trailingActions()
    }
  }
}

/** Wide enough for a standard icon button and its touch padding. */
private val RailWidth = 56.dp

/** The platform's bar for a player that fills the window, or null where the player draws its own buttons. */
@Composable
internal fun playerSystemPageBar(): SystemPageBarState? = LocalSystemPageBarState.current
  ?.takeIf { LocalPlayerFillsWindow.current }

/** The [ExpandedPlaybackTopBar] of a player that opens over the app, with its buttons in the platform's bar if it has one. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerSheetTopBar(
  overlayHost: OverlayHost,
  queueState: QueueUiState,
  showQueue: Boolean,
  onShowQueueChange: (Boolean) -> Unit,
  onClose: () -> Unit,
  containerColor: Color,
  modifier: Modifier = Modifier,
) {
  val windowSizeClass = LocalWindowSizeClass.current
  val hasQueue = queueState.queue.isNotEmpty()

  val pageBar = playerSystemPageBar()
  if (pageBar != null) {
    val isCovered = overlayHost.currentOverlayData != null
    SideEffect { pageBar.isPlayerCovered = isCovered }
    DisposableEffect(pageBar) {
      onDispose { pageBar.isPlayerCovered = false }
    }
  }
  // With its buttons beside the player the queue's go there with them, and there's nothing left in
  // the bar to take room from the cover
  val isBeside = pageBar != null && pageBar.placement != SystemPageBarState.Placement.Top
  val onClearQueue = { queueState.eventSink(QueueUiEvent.ClearQueue) }

  ExpandedPlaybackTopBar(
    hasQueue = hasQueue && !isBeside,
    showQueue = showQueue,
    onShowQueueChange = onShowQueueChange,
    onClearQueue = onClearQueue,
    navigationIcon = { PlayerCloseButton(onClick = onClose, pageBar = pageBar) },
    trailingActions = {
      HostedMiniPlayerAction(onOpened = onClose)
      when {
        pageBar == null -> CastButton()
        isBeside -> PlayerSideActions(
          pageBar = pageBar,
          hasQueue = hasQueue,
          showQueue = showQueue,
          onShowQueueChange = onShowQueueChange,
          onClearQueue = onClearQueue,
        )
        else -> PlayerRouteAction(pageBar)
      }
    },
    containerColor = containerColor,
    windowInsets = if (windowSizeClass.isSupportingPaneEnabled && !LocalPlayerFillsWindow.current) {
      WindowInsets(0.dp)
    } else {
      TopAppBarDefaults.windowInsets
    },
    queueButtonSize = ButtonDefaults.ExtraSmallContainerHeight,
    expandedHeight = when {
      isBeside -> 0.dp
      pageBar != null -> pageBar.topHeight
      else -> TopAppBarDefaults.TopAppBarExpandedHeight
    },
    modifier = modifier,
  )
}

/** AirPlay in the platform's bar. */
@Composable
internal fun PlayerRouteAction(
  pageBar: SystemPageBarState,
  modifier: Modifier = Modifier,
) {
  val actions = listOfNotNull(routeAction())
  if (actions.isEmpty()) return
  SystemPageActions(
    pageBar = pageBar,
    actions = actions,
    modifier = modifier,
    layer = SystemPageBarState.Layer.Player,
  )
}

/**
 * Everything the player has for a platform bar that runs down its side: AirPlay, then the queue
 * toggle once there is a queue, and the way to clear it while it shows. Clearing asks first, from a
 * menu. They share the bar as one page's buttons, since it only shows one set.
 */
@Composable
internal fun PlayerSideActions(
  pageBar: SystemPageBarState,
  hasQueue: Boolean,
  showQueue: Boolean,
  onShowQueueChange: (Boolean) -> Unit,
  onClearQueue: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isQueueShown = hasQueue && showQueue
  val queueLabel = stringResource(Res.string.action_queue)
  val clearLabel = stringResource(Res.string.action_clear_queue_short)
  val actions = buildList {
    routeAction()?.let(::add)
    if (hasQueue) {
      add(
        PageAction(
          icon = CampfireIcons.Rounded.QueueMusic,
          label = queueLabel,
          isSelected = isQueueShown,
          onClick = { onShowQueueChange(!isQueueShown) },
        ),
      )
    }
    if (isQueueShown) {
      add(
        PageAction(
          icon = CampfireIcons.Rounded.DeleteSweep,
          label = clearLabel,
          menu = listOf(
            PageMenuItem(
              label = clearLabel,
              icon = CampfireIcons.Rounded.DeleteSweep,
              isDestructive = true,
              onClick = onClearQueue,
            ),
          ),
        ),
      )
    }
  }
  if (actions.isEmpty()) return
  SystemPageActions(
    pageBar = pageBar,
    actions = actions,
    modifier = modifier,
    layer = SystemPageBarState.Layer.Player,
  )
}

@Composable
private fun routeAction(): PageAction? {
  val routePicker = LocalAudioRoutePicker.current ?: return null
  return PageAction(CampfireIcons.Rounded.Cast, routePicker.label, onClick = routePicker::show)
}

/** The chevron that collapses the expanded player back into the floating bar. */
@Composable
internal fun PlayerCloseButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  pageBar: SystemPageBarState? = null,
) {
  val closeLabel = stringResource(Res.string.action_close)
  if (pageBar != null) {
    SystemPageNavigation(
      pageBar = pageBar,
      action = PageAction(CampfireIcons.Rounded.KeyboardArrowDown, closeLabel, onClick = onClick),
      modifier = modifier,
      layer = SystemPageBarState.Layer.Player,
    )
    return
  }
  IconButtonTooltip(text = closeLabel, modifier = modifier) {
    IconButton(onClick = onClick) {
      PlatformIcon(CampfireIcons.Rounded.KeyboardArrowDown, contentDescription = closeLabel)
    }
  }
}
