// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.navigation.bar

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.di.rememberComponent
import app.campfire.common.compose.theme.LocalUseDarkColors
import app.campfire.core.reflect.instanceOf
import app.campfire.ui.navigation.NavigationComponent
import com.slack.circuit.runtime.screen.Screen

/** Feeds the platform's tab bar the app's destinations. Draws nothing itself. */
@Composable
fun SystemNavigationBar(
  tabBar: SystemTabBarState,
  hidden: Boolean,
  selectedNavigation: Screen,
  onNavigationSelected: (Screen) -> Unit,
  state: CampfireNavigationBarState,
  navigationComponent: NavigationComponent = rememberComponent(),
) {
  val presenter = remember(navigationComponent) {
    navigationComponent.navigationPresenterFactory()
  }
  val navigationItems = presenter.present()
  val selectedColor = MaterialTheme.colorScheme.primary
  val isDark = LocalUseDarkColors.current
  val currentOnNavigationSelected by rememberUpdatedState(onNavigationSelected)

  // The system bar is part of the safe area, so the playback bar only has to clear that
  val density = LocalDensity.current
  val bottomInset = WindowInsets.navigationBars.getBottom(density)

  SideEffect {
    tabBar.tabs = navigationItems
    tabBar.selectedIndex = navigationItems
      .indexOfFirst { it.screen.instanceOf(selectedNavigation::class) }
      .coerceAtLeast(0)
    tabBar.selectedColor = selectedColor
    tabBar.isDark = isDark
    tabBar.isHidden = hidden
    tabBar.onTabSelected = { index ->
      tabBar.tabs.getOrNull(index)?.let { currentOnNavigationSelected(it.screen) }
    }
    state.scrollOffsetLimit = 0f
    state.bottomBarOffset = bottomInset + with(density) { SystemBarSpacing.toPx() }
  }

  // Signed out, there is nowhere to navigate to
  DisposableEffect(tabBar) {
    onDispose {
      tabBar.isHidden = true
      tabBar.isDark = null
    }
  }
}

private val SystemBarSpacing = 4.dp
