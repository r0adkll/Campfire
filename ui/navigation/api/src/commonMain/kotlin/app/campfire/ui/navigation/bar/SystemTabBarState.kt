// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.navigation.bar

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.campfire.ui.navigation.HomeNavigationItem

/**
 * What the platform's own tab bar should show, when it draws one in place of the app's navigation
 * bar and rail. The platform follows these values and calls [onTabSelected] for taps.
 */
@Stable
class SystemTabBarState {
  var tabs: List<HomeNavigationItem> by mutableStateOf(emptyList())
  var selectedIndex: Int by mutableIntStateOf(0)
  var isHidden: Boolean by mutableStateOf(true)
  var selectedColor: Color by mutableStateOf(Color.Unspecified)

  /** Whether the app is dark, which it can be when the system isn't. Null while that's unknown. */
  var isDark: Boolean? by mutableStateOf(null)
  var onTabSelected: (Int) -> Unit = {}
}

/** Null where the app draws its own navigation, which is everywhere but iPhones on iOS 26 and up. */
val LocalSystemTabBarState = staticCompositionLocalOf<SystemTabBarState?> { null }
