// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.api

/**
 * Offers an exported report to the device's other apps through the platform's share sheet, so
 * the user can send it on (mail it, post it in a chat, put it in their cloud storage) without
 * going to find the file.
 */
interface ReportSharer {

  /** False where there is no share sheet: the saved file is then all the user gets. */
  val isSupported: Boolean

  /** Opens the share sheet on [export]. Returns whether it opened, and never throws. */
  suspend fun share(export: ReportExport.Saved): Boolean
}
