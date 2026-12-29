// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.app.ApplicationInfo
import app.campfire.core.app.ApplicationUrls
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.diagnostics.api.DiagnosticLogs
import app.campfire.diagnostics.api.DiagnosticReports
import app.campfire.diagnostics.api.IssueDraft
import app.campfire.diagnostics.api.IssueReporter
import app.campfire.diagnostics.api.ReportExport
import app.campfire.diagnostics.api.ReportExporter
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Drafts a bug report on GitHub through the "new issue" URL, which can fill in the fields of the
 * repository's issue form but cannot carry a file: GitHub only takes attachments from the person
 * filing, in their browser. So when there are logs, the report is exported to the user's files
 * first and the draft's logs field names the file to drop in.
 */
@ContributesBinding(AppScope::class)
@Inject
class GitHubIssueReporter(
  private val applicationInfo: ApplicationInfo,
  private val applicationUrls: ApplicationUrls,
  private val logs: DiagnosticLogs,
  private val reports: DiagnosticReports,
  private val exporter: ReportExporter,
) : IssueReporter {

  override suspend fun draft(serverVersion: String?): IssueDraft {
    val attachment = exportReport()
    val fields = buildList {
      add("template" to BUG_TEMPLATE)
      add(FIELD_APP_VERSION to applicationInfo.versionLabel())
      serverVersion?.takeIf { it.isNotBlank() }?.let { add(FIELD_SERVER_VERSION to it) }
      add(FIELD_DEVICE to applicationInfo.deviceLabel())
      if (attachment is ReportExport.Saved) {
        val folder = attachment.directory ?: "your Downloads folder"
        add(FIELD_LOGS to "Attach the diagnostic report Campfire saved to $folder: ${attachment.fileName}")
      }
    }
    val query = fields.joinToString("&") { (name, value) -> "$name=${value.encodeQueryValue()}" }
    return IssueDraft(url = "${applicationUrls.githubNewIssue}?$query", attachment = attachment)
  }

  /** Null when there is nothing worth attaching. Never throws: a failed report must not block the issue. */
  private suspend fun exportReport(): ReportExport? {
    return try {
      if (!logs.isSupported || !reports.isSupported || logs.sizeBytes() == 0L) return null
      exporter.export(reports.collect())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      bark(LogPriority.WARN, throwable = e) { "Collecting a report for the issue failed" }
      ReportExport.Failed(e)
    }
  }

  companion object {
    // The ids of the fields in .github/ISSUE_TEMPLATE/bug_report.yml, which GitHub fills from
    // query parameters of the same name. Renaming a field there silently stops it being filled.
    const val BUG_TEMPLATE = "bug_report.yml"
    const val FIELD_APP_VERSION = "app-version"
    const val FIELD_SERVER_VERSION = "server-version"
    const val FIELD_DEVICE = "device"
    const val FIELD_LOGS = "logs"
  }
}

/** Percent-encodes [this] for use as a URL query value: everything but RFC 3986's unreserved characters. */
internal fun String.encodeQueryValue(): String = buildString {
  for (byte in this@encodeQueryValue.encodeToByteArray()) {
    val char = byte.toInt().toChar()
    if (char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' || char in "-._~") {
      append(char)
    } else {
      append('%').append((byte.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
    }
  }
}
