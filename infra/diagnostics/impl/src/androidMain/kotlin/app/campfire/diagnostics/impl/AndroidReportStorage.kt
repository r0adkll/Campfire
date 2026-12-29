// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import android.app.Application
import app.campfire.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import java.io.File

/** In the cache, so the system can reclaim a report that was never sent. */
@ContributesBinding(AppScope::class)
@Inject
class AndroidReportStorage(
  private val application: Application,
) : ReportStorage {
  override fun directory(): String = File(application.cacheDir, "diagnostic-reports").absolutePath
}
