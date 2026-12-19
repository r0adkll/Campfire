// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose.widgets.pagebar

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.layout.ContentLayout
import app.campfire.common.compose.layout.LocalContentLayout
import app.campfire.common.compose.layout.LocalSupportingContentState
import app.campfire.common.compose.layout.SupportingContentState
import com.slack.circuit.foundation.LocalRecordLifecycle
import com.slack.circuit.foundation.RecordLifecycle

/**
 * A button of the page, for the platform's own bar, which draws its own symbol for [icon]. One with a
 * [menu] opens that instead of calling [onClick]. A toggle shows as on while [isSelected].
 */
class PageAction(
  val icon: ImageVector,
  val label: String,
  val isEnabled: Boolean = true,
  val menu: List<PageMenuItem> = emptyList(),
  val isSelected: Boolean = false,
  val onClick: () -> Unit = {},
)

/** An entry of a [PageAction]'s menu. Those with a [color] show as swatches of it. */
class PageMenuItem(
  val label: String,
  val icon: ImageVector? = null,
  val color: Color = Color.Unspecified,
  val isDestructive: Boolean = false,
  val onClick: () -> Unit,
)

/**
 * The buttons of the page on screen, where the platform draws them in a bar of its own. Pages add
 * theirs with [NavigationBackButton][app.campfire.common.compose.widgets.NavigationBackButton] and
 * [SystemPageActions].
 */
@Stable
class SystemPageBarState {
  var placement: Placement by mutableStateOf(Placement.Top)

  /** How tall the bar is across the top, so that titles line up with its buttons. */
  var topHeight: Dp by mutableStateOf(54.dp)

  /**
   * Whose buttons to show, or null for none while something covers them. The platform draws its bar
   * over everything.
   */
  var visibleLayer: Layer? by mutableStateOf(Layer.Page)

  /** Whether the player has a sheet of its own open over its buttons. */
  var isPlayerCovered: Boolean by mutableStateOf(false)

  private val navigationEntries = mutableStateListOf<Entry>()
  private val actionEntries = mutableStateListOf<Entry>()

  val navigation: List<PageAction> get() = navigationEntries.current()
  val actions: List<PageAction> get() = actionEntries.current()

  internal fun entries(isNavigation: Boolean): MutableList<Entry> =
    if (isNavigation) navigationEntries else actionEntries

  // Two pages are composed while one gives way to the other, and only one of them is current
  private fun List<Entry>.current(): List<PageAction> =
    lastOrNull { it.layer == visibleLayer && it.lifecycle.isActive }
      ?.takeUnless { it.layer == Layer.Player && isPlayerCovered }
      ?.actions
      .orEmpty()

  enum class Placement { Top, Start, End }

  /** The player covers the page, and has buttons of its own. */
  enum class Layer { Page, Player }

  internal class Entry(val lifecycle: RecordLifecycle, val layer: Layer) {
    var actions: List<PageAction> by mutableStateOf(emptyList())
  }
}

/** Null where pages draw their own buttons, which is everywhere but iPhones on iOS 26 and up. */
val LocalSystemPageBarState = staticCompositionLocalOf<SystemPageBarState?> { null }

/**
 * The platform's bar, if it should hold this page's buttons. With the supporting pane open there
 * are two pages on screen and one bar, so it goes to the pane when it runs alongside it. The other
 * page draws its own.
 */
@Composable
fun currentSystemPageBar(): SystemPageBarState? {
  val pageBar = LocalSystemPageBarState.current ?: return null
  val isPaneOpen = LocalSupportingContentState.current == SupportingContentState.Open
  val isBeside = when (LocalContentLayout.current) {
    ContentLayout.Supporting -> isPaneOpen && pageBar.placement == SystemPageBarState.Placement.End
    ContentLayout.Root -> !isPaneOpen
  }
  return pageBar.takeIf { isBeside }
}

/**
 * Puts [actions] in the platform's bar, first to last, while this is composed. Where that bar runs
 * across the top, this takes up the room the buttons cover.
 */
@Composable
fun SystemPageActions(
  pageBar: SystemPageBarState,
  actions: List<PageAction>,
  modifier: Modifier = Modifier,
  layer: SystemPageBarState.Layer = SystemPageBarState.Layer.Page,
) {
  SystemPageBarEntry(pageBar, actions, isNavigation = false, layer, modifier)
}

/** Puts the button that leaves the page in the platform's bar, as [SystemPageActions] does the others. */
@Composable
fun SystemPageNavigation(
  pageBar: SystemPageBarState,
  action: PageAction,
  modifier: Modifier = Modifier,
  layer: SystemPageBarState.Layer = SystemPageBarState.Layer.Page,
) {
  SystemPageBarEntry(pageBar, listOf(action), isNavigation = true, layer, modifier)
}

@Composable
private fun SystemPageBarEntry(
  pageBar: SystemPageBarState,
  actions: List<PageAction>,
  isNavigation: Boolean,
  layer: SystemPageBarState.Layer,
  modifier: Modifier,
) {
  val lifecycle = LocalRecordLifecycle.current
  val entry = remember(lifecycle, layer) { SystemPageBarState.Entry(lifecycle, layer) }
  SideEffect { entry.actions = actions }
  DisposableEffect(pageBar, entry) {
    val entries = pageBar.entries(isNavigation)
    entries += entry
    onDispose { entries -= entry }
  }

  if (pageBar.placement == SystemPageBarState.Placement.Top) {
    Spacer(modifier.width(if (isNavigation) NavigationSpace else ActionSpace * actions.size))
  }
}

private val NavigationSpace = 68.dp
private val ActionSpace = 52.dp
