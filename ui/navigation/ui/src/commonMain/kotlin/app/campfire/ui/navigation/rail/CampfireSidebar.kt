// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.navigation.rail

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.LocalFloatingNavigationOverlay
import app.campfire.common.compose.LocalWindowSizeClass
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.PlatformIcon
import app.campfire.common.compose.icons.rounded.SideNavigation
import app.campfire.common.compose.layout.isWidthAtLeastExpanded
import app.campfire.common.compose.widgets.IconButtonTooltip
import app.campfire.common.screens.DownloadsScreen
import app.campfire.common.screens.SettingsScreen
import app.campfire.common.screens.StatisticsScreen
import app.campfire.discover.api.screen.UpcomingScreen
import app.campfire.ui.navigation.HomeNavigationItem
import app.campfire.ui.navigation.HomeNavigationItemIcon
import com.slack.circuit.runtime.screen.Screen

/** What the sidebar's button says it will do, closed and open. */
internal data class SidebarToggleLabels(val expand: String, val collapse: String)

/** The sidebar's destinations in the groups it shows them in. */
internal data class SidebarSections(
  /** The places to browse the library from. */
  val browse: List<HomeNavigationItem>,
  /** What the listener has coming, has done and has on the device. */
  val activity: List<HomeNavigationItem>,
  /** Kept at the bottom, whatever the length of the rest. */
  val pinned: List<HomeNavigationItem>,
)

internal fun List<HomeNavigationItem>.toSidebarSections(): SidebarSections {
  val pinned = filter { it.screen is SettingsScreen }
  val activity = filter {
    it.screen is UpcomingScreen || it.screen is StatisticsScreen || it.screen is DownloadsScreen
  }
  return SidebarSections(
    browse = this - pinned.toSet() - activity.toSet(),
    activity = activity,
    pinned = pinned,
  )
}

/**
 * The wide rail as a sidebar, for where it floats as glass over the content: a button at the top
 * that collapses it, full-width rows with the selected one highlighted, the destinations in
 * groups and Settings kept at the bottom, with [actions] under it while open; they are handed
 * what closes a sidebar that is open over the content, as are the [cards] under the header.
 * Swiping along it opens and closes it too. It has no surface of its own, as it sits on the glass.
 */
@Composable
internal fun CampfireSidebar(
  state: WideNavigationRailUiState,
  selectedNavigation: Screen,
  onNavigationSelected: (Screen) -> Unit,
  toggleLabels: SidebarToggleLabels,
  accountContent: @Composable WideNavigationRailHeaderScope.() -> Unit,
  modifier: Modifier = Modifier,
  actions: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
  cards: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
) {
  // Short of Expanded there isn't the room to keep it open beside the content, so it starts
  // collapsed, opens over the content and closes again once somewhere is picked
  val opensOverContent = !LocalWindowSizeClass.current.isWidthAtLeastExpanded
  var openOverContent by rememberSaveable { mutableStateOf(false) }
  val expanded = if (opensOverContent) openOverContent else state.expanded
  val overlay = LocalFloatingNavigationOverlay.current
  if (overlay != null && opensOverContent && openOverContent) {
    DisposableEffect(overlay) {
      overlay.onDismiss = { openOverContent = false }
      onDispose { overlay.onDismiss = null }
    }
  }
  val toggleLabel = if (expanded) toggleLabels.collapse else toggleLabels.expand
  val headerScope = remember(expanded, toggleLabel, opensOverContent, state.eventSink) {
    WideNavigationRailHeaderScope(
      expanded = expanded,
      toggleLabel = toggleLabel,
      onToggle = {
        if (opensOverContent) {
          openOverContent = !openOverContent
        } else {
          state.eventSink(WideNavigationRailUiEvent.ToggleExpanded)
        }
      },
    )
  }
  val width by animateDpAsState(if (expanded) SidebarExpandedWidth else SidebarCollapsedWidth)
  val toggleStartPadding by animateDpAsState(if (expanded) 4.dp else (SidebarCollapsedWidth - ToggleSize) / 2)
  val headerStartPadding by animateDpAsState(if (expanded) SidebarPadding else CollapsedHeaderStartPadding)
  val sections = remember(state.navigationItems) { state.navigationItems.toSidebarSections() }

  val row: @Composable (HomeNavigationItem) -> Unit = { item ->
    SidebarRow(
      item = item,
      selected = item.screen == selectedNavigation,
      expanded = expanded,
      onClick = {
        openOverContent = false
        onNavigationSelected(item.screen)
      },
    )
  }

  // Pushed towards the edge it closes, pulled away from it it opens
  val swipeDistance = with(LocalDensity.current) { SwipeDistance.toPx() }
  val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
  var swiped by remember { mutableFloatStateOf(0f) }
  val swipe = rememberDraggableState { delta ->
    swiped += delta * towardsEnd
    if ((expanded && swiped < -swipeDistance) || (!expanded && swiped > swipeDistance)) {
      swiped = 0f
      headerScope.onToggle()
    }
  }

  Column(
    modifier = modifier
      .width(width)
      .draggable(
        state = swipe,
        orientation = Orientation.Horizontal,
        onDragStarted = { swiped = 0f },
      )
      .padding(vertical = SidebarVerticalPadding),
  ) {
    IconButtonTooltip(
      text = headerScope.toggleLabel,
      modifier = Modifier.padding(start = toggleStartPadding),
    ) {
      IconButton(onClick = headerScope.onToggle) {
        PlatformIcon(
          icon = CampfireIcons.Rounded.SideNavigation,
          contentDescription = headerScope.toggleLabel,
          tint = MaterialTheme.colorScheme.primary,
        )
      }
    }

    // The card keeps its width while the sidebar closes over it
    Box(
      Modifier
        .padding(start = headerStartPadding, top = 4.dp)
        .wrapContentWidth(Alignment.Start, unbounded = true),
    ) {
      headerScope.accountContent()
    }

    if (cards != null && expanded) {
      Box(Modifier.padding(horizontal = SidebarPadding)) {
        cards { openOverContent = false }
      }
    }

    Spacer(Modifier.height(SectionSpacing))

    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(RowSpacing),
    ) {
      sections.browse.forEach { row(it) }
      if (sections.browse.isNotEmpty() && sections.activity.isNotEmpty()) {
        Spacer(Modifier.height(SectionSpacing - RowSpacing))
      }
      sections.activity.forEach { row(it) }
    }

    if (sections.pinned.isNotEmpty()) {
      Column(
        modifier = Modifier.padding(top = RowSpacing),
        verticalArrangement = Arrangement.spacedBy(RowSpacing),
      ) {
        sections.pinned.forEach { row(it) }
      }
    }

    // Three buttons side by side need the sidebar open
    if (actions != null && expanded) {
      Box(Modifier.padding(start = SidebarPadding, top = 8.dp, end = SidebarPadding)) {
        actions { openOverContent = false }
      }
    }
  }
}

@Composable
private fun SidebarRow(
  item: HomeNavigationItem,
  selected: Boolean,
  expanded: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val highlight = if (selected) {
    MaterialTheme.colorScheme.primary.copy(alpha = SelectedHighlightAlpha)
  } else {
    Color.Transparent
  }
  val icon: @Composable () -> Unit = {
    // The same icon selected or not, as the highlight is what marks the row
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
      HomeNavigationItemIcon(item = item, selected = false)
    }
  }

  if (expanded) {
    Row(
      modifier = modifier
        .fillMaxWidth()
        .padding(horizontal = SidebarPadding)
        .heightIn(min = RowMinHeight)
        .clip(RowShape)
        .background(highlight)
        .selectable(selected = selected, role = Role.Tab, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      icon()
      Spacer(Modifier.width(14.dp))
      Text(
        text = item.label,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  } else {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp)
        .clip(RowShape)
        .selectable(selected = selected, role = Role.Tab, onClick = onClick)
        .padding(vertical = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier = Modifier
          .size(width = 56.dp, height = 32.dp)
          .clip(RowShape)
          .background(highlight),
        contentAlignment = Alignment.Center,
      ) {
        icon()
      }
      Text(
        text = item.label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
  }
}

/** The account switcher card's width with [SidebarPadding] either side of it. */
private val SidebarExpandedWidth = 256.dp
private val SidebarCollapsedWidth = 96.dp
private val SidebarPadding = 12.dp
private val SidebarVerticalPadding = 8.dp

/** Centres the switcher's 56dp icon in the collapsed sidebar. */
private val CollapsedHeaderStartPadding = 20.dp
private val ToggleSize = 48.dp

/** How far a swipe along the sidebar travels before it opens or closes. */
private val SwipeDistance = 32.dp

private val RowMinHeight = 44.dp
private val RowSpacing = 2.dp
private val SectionSpacing = 20.dp
private val RowShape = RoundedCornerShape(12.dp)
private const val SelectedHighlightAlpha = 0.14f
