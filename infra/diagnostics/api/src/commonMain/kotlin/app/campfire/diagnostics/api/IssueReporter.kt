// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.api

/** Starts a bug report on Campfire's issue tracker. */
interface IssueReporter {

  /**
   * Drafts a new issue with what the app knows already filled in. When there are diagnostic logs,
   * a report is exported too and the draft says which file to attach: an issue can only take an
   * attachment from the person filing it, in their browser.
   *
   * @param serverVersion the Audiobookshelf server's version, when signed in to one
   */
  suspend fun draft(serverVersion: String? = null): IssueDraft
}

data class IssueDraft(
  /** Opens the new issue, filled in, in a browser. */
  val url: String,
  /** What became of the report to attach, or null when none was collected. */
  val attachment: ReportExport? = null,
)
