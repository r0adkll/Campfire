// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl.logging

import androidx.annotation.OptIn
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import app.campfire.core.app.AppInitializer
import app.campfire.core.app.ApplicationInfo
import app.campfire.core.di.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/**
 * Routes Media3's logging through Heartwood in debug builds, where Heartwood carries both the
 * logcat bark and the log file. Release builds register no logcat bark, so Media3 keeps its
 * own logger there.
 */
@OptIn(UnstableApi::class)
@ContributesIntoSet(AppScope::class)
@Inject
class Media3LoggingInitializer(
  private val applicationInfo: ApplicationInfo,
) : AppInitializer {

  // Before anything builds a player.
  override val priority: Int = AppInitializer.HIGHEST_PRIORITY

  override suspend fun onInitialize() {
    if (applicationInfo.debugBuild) {
      Log.setLogger(HeartwoodMedia3Logger)
    }
  }
}
