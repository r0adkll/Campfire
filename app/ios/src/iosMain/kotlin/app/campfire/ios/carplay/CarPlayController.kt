// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.carplay

import app.campfire.core.di.AppScope
import app.campfire.core.di.ComponentHolder
import app.campfire.core.logging.Cork
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import platform.CarPlay.CPInterfaceController

/**
 * Owns the car's screen for as long as it is connected. What it shows belongs to the signed-in
 * account, and the user graph is rebuilt on every session change (sign in, sign out, switching
 * campsites), so each new graph's [CarPlayLibrary] takes the screen over from the last.
 */
@SingleIn(AppScope::class)
@Inject
class CarPlayController {

  private var scope: CoroutineScope? = null

  fun connect(interfaceController: CPInterfaceController) {
    disconnect()
    ibark { "CarPlay connected" }

    // CarPlay's templates are main-thread only
    val scope = CoroutineScope(
      SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, throwable ->
        ebark(throwable = throwable) { "CarPlay failed" }
      },
    )
    this.scope = scope

    scope.launch {
      ComponentHolder.subscribe<CarPlayUserComponent>()
        .distinctUntilChanged()
        .collectLatest { userComponent ->
          userComponent.carPlayLibrary.show(interfaceController)
        }
    }
  }

  fun disconnect() {
    scope?.let {
      ibark { "CarPlay disconnected" }
      it.cancel()
    }
    scope = null
  }

  private companion object : Cork {
    override val tag: String = "CarPlay"
  }
}
