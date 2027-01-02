// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import app.campfire.core.di.AppScope
import app.campfire.diagnostics.api.DiagnosticSource
import app.campfire.diagnostics.api.ReportBuilder
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import kotlin.time.Instant

/**
 * `process-exits.txt`: the system's own record of why Campfire's processes last ended, newest
 * first. This is what tells a crash from an ANR from the system reclaiming memory overnight,
 * which the app's own log cannot: it stops at the same line in all three. The newest ANRs also
 * bring the stack dump the system took of every thread.
 */
@ContributesIntoSet(AppScope::class, binding = binding<DiagnosticSource>())
@Inject
class ProcessExitSource(
  private val application: Application,
) : DiagnosticSource {

  override suspend fun contribute(report: ReportBuilder) {
    val activityManager = application.getSystemService(ActivityManager::class.java) ?: return
    val exits = activityManager.getHistoricalProcessExitReasons(null, 0, MAX_EXITS)
    if (exits.isEmpty()) return

    report.text(NAME, formatProcessExits(exits.map { it.toProcessExit() }))

    exits.filter { it.reason == ApplicationExitInfo.REASON_ANR }
      .take(MAX_ANR_TRACES)
      .forEach { exit ->
        val trace = exit.traceInputStream?.use { it.readBytes().decodeToString() } ?: return@forEach
        report.text("anr/anr-${exit.timestamp}.txt", trace)
      }
  }

  private fun ApplicationExitInfo.toProcessExit() = ProcessExit(
    time = Instant.fromEpochMilliseconds(timestamp),
    process = processName,
    pid = pid,
    reason = reasonName(reason),
    status = status,
    importance = importanceName(importance),
    description = description,
    pssKb = pss,
    rssKb = rss,
  )

  private fun reasonName(reason: Int) = when (reason) {
    ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
    ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
    ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
    ApplicationExitInfo.REASON_CRASH -> "CRASH"
    ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
    ApplicationExitInfo.REASON_ANR -> "ANR"
    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INITIALIZATION_FAILURE"
    ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
    ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
    ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
    ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
    ApplicationExitInfo.REASON_OTHER -> "OTHER"
    ApplicationExitInfo.REASON_FREEZER -> "FREEZER"
    ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "PACKAGE_STATE_CHANGE"
    ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "PACKAGE_UPDATED"
    else -> "UNKNOWN($reason)"
  }

  private fun importanceName(importance: Int) = when (importance) {
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "FOREGROUND"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "FOREGROUND_SERVICE"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_TOP_SLEEPING -> "TOP_SLEEPING"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "VISIBLE"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE -> "PERCEPTIBLE"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_CANT_SAVE_STATE -> "CANT_SAVE_STATE"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "SERVICE"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "CACHED"
    ActivityManager.RunningAppProcessInfo.IMPORTANCE_GONE -> "GONE"
    else -> "UNKNOWN($importance)"
  }

  companion object {
    const val NAME = "process-exits.txt"
    private const val MAX_EXITS = 16
    private const val MAX_ANR_TRACES = 2
  }
}
