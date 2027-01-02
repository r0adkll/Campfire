// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl.logging

import androidx.annotation.OptIn
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import app.campfire.core.app.AppInitializer
import app.campfire.core.app.ApplicationInfo
import app.campfire.core.di.AppScope
import app.campfire.core.di.qualifier.ForScope
import app.campfire.diagnostics.api.DiagnosticLogs
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Routes Media3's logging through Heartwood wherever something is listening for it: always in
 * debug builds, where Heartwood carries the logcat bark and the log file, and in release builds
 * while the user has diagnostic logs turned on. Otherwise Media3 keeps its own logger.
 */
@OptIn(UnstableApi::class)
@ContributesIntoSet(AppScope::class)
@Inject
class Media3LoggingInitializer(
  private val applicationInfo: ApplicationInfo,
  private val diagnosticLogs: DiagnosticLogs,
  @ForScope(AppScope::class) private val applicationScope: CoroutineScope,
) : AppInitializer {

  /** What Media3 logs through while nothing is listening on Heartwood. Replaced in tests. */
  internal var media3Logger: Log.Logger = Log.Logger.DEFAULT

  // Before anything builds a player.
  override val priority: Int = AppInitializer.HIGHEST_PRIORITY

  override suspend fun onInitialize() {
    if (applicationInfo.debugBuild) {
      Log.setLogger(HeartwoodMedia3Logger)
      return
    }
    // The first value is applied here, before this initializer returns; later ones follow the
    // user switching the logs on and off in settings.
    applyLogger(diagnosticLogs.enabled.value)
    applicationScope.launch {
      diagnosticLogs.enabled.collect(::applyLogger)
    }
  }

  private fun applyLogger(logsEnabled: Boolean) {
    Log.setLogger(if (logsEnabled) HeartwoodMedia3Logger else media3Logger)
  }
}
