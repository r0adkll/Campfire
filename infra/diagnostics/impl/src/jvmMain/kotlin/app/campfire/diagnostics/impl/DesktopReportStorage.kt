// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import java.io.File

@ContributesBinding(AppScope::class)
@Inject
class DesktopReportStorage : ReportStorage {
  override fun directory(): String =
    File(System.getProperty("java.io.tmpdir"), "campfire-diagnostic-reports").absolutePath
}
