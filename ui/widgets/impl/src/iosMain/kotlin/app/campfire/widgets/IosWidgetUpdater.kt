// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets

import app.campfire.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Duration

/**
 * Does nothing: iOS widgets run outside the app and count the playing position up themselves, so
 * they are fed by [app.campfire.widgets.snapshot.IosWidgetSnapshotPublisher] instead, which only
 * writes when something other than the clock changes.
 */
@ContributesBinding(AppScope::class)
@Inject
class IosWidgetUpdater : WidgetUpdater {
  override suspend fun updatePlayerWidget(
    currentTime: Duration?,
    currentDuration: Duration?,
    playbackSpeed: Float?,
  ) = Unit
}
