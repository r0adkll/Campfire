// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.widgets.pagebar.PageAction
import app.campfire.common.compose.widgets.pagebar.PageActionIcon
import app.campfire.common.compose.widgets.pagebar.PageMenuItem
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState
import app.campfire.core.di.UiScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import platform.UIKit.UIColor

/** A page's button as UIKit needs it. [symbol] is the SF Symbol's name. */
data class SystemPageButton(
  val symbol: String,
  val label: String,
  val isEnabled: Boolean,
  val menu: List<SystemPageMenuItem>,
)

/** An entry of a [SystemPageButton]'s menu. Those with a [color] are swatches of it. */
data class SystemPageMenuItem(
  val label: String,
  val color: UIColor?,
  val isDestructive: Boolean,
)

/** The UIKit navigation bar around the app. Swift implements this. */
interface SystemPageBarHost {
  fun updatePage(navigation: List<SystemPageButton>, actions: List<SystemPageButton>)
}

/** Joins the buttons of the page on screen to the UIKit navigation bar, when Swift attaches one as [host]. */
@SingleIn(UiScope::class)
@Inject
class SystemPageBar {
  var host: SystemPageBarHost? = null

  private val state = SystemPageBarState()

  internal val stateOrNull: SystemPageBarState?
    get() = state.takeIf { host != null }

  /** The bar runs across the top, [height] points tall. */
  fun placeAtTop(height: Double) {
    state.placement = SystemPageBarState.Placement.Top
    state.topHeight = height.dp
  }

  /** The bar runs down a side of the screen, as on the iPhone Duo. */
  fun placeAtSide(isTrailing: Boolean) {
    state.placement = if (isTrailing) SystemPageBarState.Placement.End else SystemPageBarState.Placement.Start
  }

  fun selectNavigation(index: Int) {
    state.navigation.getOrNull(index)?.onClick?.invoke()
  }

  fun selectAction(index: Int) {
    state.actions.getOrNull(index)?.onClick?.invoke()
  }

  fun selectMenuItem(actionIndex: Int, index: Int) {
    state.actions.getOrNull(actionIndex)?.menu?.getOrNull(index)?.onClick?.invoke()
  }

  @Composable
  internal fun UpdateHostEffect() {
    val host = host ?: return
    LaunchedEffect(host) {
      // Compared as what UIKit shows, so that new click handlers alone don't rebuild an open menu
      snapshotFlow {
        if (state.isCovered) {
          Buttons(emptyList(), emptyList())
        } else {
          Buttons(state.navigation.map(PageAction::toButton), state.actions.map(PageAction::toButton))
        }
      }.collect { (navigation, actions) -> host.updatePage(navigation, actions) }
    }
  }

  private data class Buttons(
    val navigation: List<SystemPageButton>,
    val actions: List<SystemPageButton>,
  )
}

private fun PageAction.toButton() = SystemPageButton(
  symbol = when (icon) {
    PageActionIcon.Back -> "chevron.left"
    PageActionIcon.Close -> "xmark"
    PageActionIcon.Theme -> "paintpalette"
    PageActionIcon.AddToCollection -> "plus.square.on.square"
    PageActionIcon.More -> "ellipsis"
    PageActionIcon.Settings -> "gearshape"
  },
  label = label,
  isEnabled = isEnabled,
  menu = menu.map(PageMenuItem::toSystemItem),
)

private fun PageMenuItem.toSystemItem() = SystemPageMenuItem(
  label = label,
  color = color.toUIColor(),
  isDestructive = isDestructive,
)
