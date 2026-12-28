// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.app.ApplicationInfo
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogRedaction
import app.campfire.core.time.FatherTime
import app.campfire.diagnostics.api.DiagnosticLogs
import app.campfire.diagnostics.api.DiagnosticSource
import app.campfire.diagnostics.api.ReportBuilder
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import kotlin.time.Instant

/** `about.txt`: which build, on what device, and how the logs beside it were collected. */
@ContributesIntoSet(AppScope::class, binding = binding<DiagnosticSource>())
@Inject
class AppInfoSource(
  private val applicationInfo: ApplicationInfo,
  private val logs: DiagnosticLogs,
  private val fatherTime: FatherTime,
) : DiagnosticSource {

  override suspend fun contribute(report: ReportBuilder) {
    report.text(NAME, about())
  }

  private fun about() = buildString {
    appendLine("Campfire ${applicationInfo.versionLabel()}")
    appendLine("Package: ${applicationInfo.packageName}")
    applicationInfo.buildCommit?.let { commit ->
      commit.time?.let { appendLine("Commit time: $it") }
      commit.subject?.let { appendLine("Commit subject: $it") }
    }
    appendLine("Debug build: ${applicationInfo.debugBuild}")
    appendLine("Device: ${applicationInfo.deviceLabel()}")
    // UTC, like the commit time above and the process exits beside this file.
    appendLine("Collected: ${Instant.fromEpochMilliseconds(fatherTime.nowInEpochMillis())}")
    appendLine("Diagnostic logs: ${if (logs.enabled.value) "collecting" else "off"}")
    // Debug builds log raw server addresses; anyone reading the report should know which they hold.
    appendLine("Log redaction: ${if (LogRedaction.enabled) "on" else "OFF - logs contain server addresses"}")
  }

  companion object {
    const val NAME = "about.txt"
  }
}

/** `1.4.0 (1040099) Alpha [220c0be]`: the version as a bug report wants it. */
internal fun ApplicationInfo.versionLabel(): String = buildString {
  append(versionName).append(" (").append(versionCode).append(") ").append(flavor.name)
  buildCommit?.sha?.let { append(" [").append(it).append(']') }
}

/** `Google Pixel 9 (Android 16, SDK 36)`, or just the OS where the device has no model to name. */
internal fun ApplicationInfo.deviceLabel(): String {
  // On Android osVersion is the SDK level, which reads as the wrong Android version on its own.
  val os = if (osRelease != null && sdkVersion != null) "$osName $osRelease, SDK $sdkVersion" else "$osName $osVersion"
  val device = listOfNotNull(manufacturer, model).joinToString(" ").ifBlank { null }
  return if (device != null) "$device ($os)" else os
}
