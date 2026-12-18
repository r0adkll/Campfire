// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import app.campfire.core.di.UiScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * The fold of an iPhone Duo standing half open, which Compose's window posture never reports.
 * Swift watches the hinge and tells this where the fold lies.
 */
@SingleIn(UiScope::class)
@Inject
class SystemFold {
  /** In the Compose view's points, or null when there's no fold across the window. */
  internal var tabletopFold: DpRect? by mutableStateOf(null)
    private set

  fun showTabletop(left: Double, top: Double, right: Double, bottom: Double) {
    tabletopFold = DpRect(left.dp, top.dp, right.dp, bottom.dp)
  }

  fun clearTabletop() {
    tabletopFold = null
  }
}
