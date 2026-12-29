// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.di.AppScope
import app.campfire.diagnostics.api.ReportExport
import app.campfire.diagnostics.api.ReportSharer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** For a platform with no share sheet to open; one that has it replaces this. */
@ContributesBinding(AppScope::class)
@Inject
class NoReportSharer : ReportSharer {
  override val isSupported: Boolean = false
  override suspend fun share(export: ReportExport.Saved): Boolean = false
}
