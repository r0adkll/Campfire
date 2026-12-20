// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.carplay

import app.campfire.core.di.AppScope
import app.campfire.core.di.ComponentHolder
import app.campfire.core.di.UserScope
import dev.zacsweers.metro.ContributesTo
import platform.CarPlay.CPInterfaceController

/**
 * Called from the CarPlay scene delegate (`CarPlaySceneDelegate.swift`) when a car connects.
 * CarPlay can launch the app without the iPhone's own scene, so nothing here leans on the
 * Compose UI having started.
 */
fun carPlayDidConnect(interfaceController: CPInterfaceController) {
  ComponentHolder.component<CarPlayComponent>().carPlayController.connect(interfaceController)
}

/** Called from the CarPlay scene delegate when the car disconnects. */
fun carPlayDidDisconnect() {
  ComponentHolder.component<CarPlayComponent>().carPlayController.disconnect()
}

@ContributesTo(AppScope::class)
interface CarPlayComponent {
  val carPlayController: CarPlayController
}

@ContributesTo(UserScope::class)
interface CarPlayUserComponent {
  val carPlayLibrary: CarPlayLibrary
}
