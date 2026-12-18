// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.outline.Podcasts
import app.campfire.common.screens.AuthorsScreen
import app.campfire.common.screens.HomeScreen
import app.campfire.common.screens.SeriesScreen
import app.campfire.core.di.UiScope
import app.campfire.playlists.api.screen.PlaylistsScreen
import app.campfire.podcasts.api.screen.LatestEpisodesScreen
import app.campfire.ui.navigation.HomeNavigationItem
import app.campfire.ui.navigation.bar.SystemTabBarState
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import platform.UIKit.UIColor

/** A tab as UIKit needs it. [symbol] is the SF Symbol's name. */
class SystemTab(
  val id: String,
  val title: String,
  val symbol: String,
)

/** The UIKit tab bar around the app. Swift implements this. */
interface SystemTabBarHost {
  fun update(tabs: List<SystemTab>, selectedIndex: Int, isHidden: Boolean, selectedColor: UIColor?)

  /** Null follows the system. */
  fun updateStyle(isDark: Boolean?)
}

/** Joins the app's navigation to the UIKit tab bar, when Swift attaches one as [host]. */
@SingleIn(UiScope::class)
@Inject
class SystemTabBar {
  var host: SystemTabBarHost? = null

  private val state = SystemTabBarState()

  internal val stateOrNull: SystemTabBarState?
    get() = state.takeIf { host != null }

  fun select(index: Int) {
    state.onTabSelected(index)
  }

  @Composable
  internal fun UpdateHostEffect() {
    val host = host ?: return
    LaunchedEffect(host) {
      snapshotFlow { state.isDark }.collect { isDark -> host.updateStyle(isDark) }
    }
    LaunchedEffect(host) {
      snapshotFlow {
        HostState(state.tabs, state.selectedIndex, state.isHidden, state.selectedColor)
      }.collect { (tabs, selectedIndex, isHidden, selectedColor) ->
        host.update(
          tabs = tabs.map(HomeNavigationItem::toSystemTab),
          selectedIndex = selectedIndex,
          isHidden = isHidden,
          selectedColor = selectedColor.toUIColor(),
        )
      }
    }
  }

  private data class HostState(
    val tabs: List<HomeNavigationItem>,
    val selectedIndex: Int,
    val isHidden: Boolean,
    val selectedColor: Color,
  )
}

private fun HomeNavigationItem.toSystemTab(): SystemTab = SystemTab(
  id = label,
  title = label,
  symbol = when (screen) {
    is HomeScreen -> "house"
    is LatestEpisodesScreen -> "list.bullet"
    is SeriesScreen -> "square.stack"
    is AuthorsScreen -> "person.2"
    is PlaylistsScreen -> "list.bullet.rectangle"
    // Podcast libraries show the library screen as Shows
    else -> if (iconImageVector == CampfireIcons.Outline.Podcasts) {
      "dot.radiowaves.left.and.right"
    } else {
      "books.vertical"
    }
  },
)

internal fun Color.toUIColor(): UIColor? = if (isSpecified) {
  UIColor(
    red = red.toDouble(),
    green = green.toDouble(),
    blue = blue.toDouble(),
    alpha = alpha.toDouble(),
  )
} else {
  null
}
