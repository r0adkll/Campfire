// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import android.app.Application
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import app.campfire.core.ComponentActivityPlugin
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.diagnostics.api.ReportExport
import app.campfire.diagnostics.api.ReportSharer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import java.lang.ref.WeakReference

/**
 * Opens the system share sheet on the copy of the report [MediaStoreReportExporter] saved to
 * Downloads. Sharing that copy rather than the one in the app's cache means the app needs no
 * file provider of its own, and what the user sends is the file they can also find later.
 */
@ContributesBinding(AppScope::class, replaces = [NoReportSharer::class])
@Inject
class AndroidReportSharer(
  private val application: Application,
  private val activityHolder: ShareActivityHolder,
) : ReportSharer {

  override val isSupported: Boolean = true

  override suspend fun share(export: ReportExport.Saved): Boolean {
    val uri = export.uri?.let(Uri::parse) ?: return false
    return try {
      val chooser = Intent.createChooser(shareIntent(export.fileName, uri), null)
      // From the activity the sheet, and the app picked in it, open over Campfire and Back
      // returns to it. Without one they can only start as a task of their own.
      val activity = activityHolder.activity
      if (activity != null) {
        activity.startActivity(chooser)
      } else {
        application.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      }
      true
    } catch (e: Exception) {
      bark(LogPriority.WARN, throwable = e) { "Opening the share sheet for the diagnostic report failed" }
      false
    }
  }

  private fun shareIntent(fileName: String, uri: Uri): Intent {
    return Intent(Intent.ACTION_SEND).apply {
      type = REPORT_MIME_TYPE
      putExtra(Intent.EXTRA_STREAM, uri)
      // Mail apps make this the subject line.
      putExtra(Intent.EXTRA_SUBJECT, fileName)
      // The grant only reaches the chosen app through the clip, which also names the file in
      // the sheet's preview.
      clipData = ClipData.newUri(application.contentResolver, fileName, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }
}

/** The share sheet opens from an Activity, so this tracks the current one. */
@SingleIn(AppScope::class)
@Inject
@ContributesIntoSet(AppScope::class, binding = binding<ComponentActivityPlugin>())
class ShareActivityHolder : ComponentActivityPlugin {

  private var reference: WeakReference<ComponentActivity>? = null

  val activity: ComponentActivity?
    get() = reference?.get()

  override fun register(activity: ComponentActivity) {
    reference = WeakReference(activity)
  }

  override fun unregister() {
    reference = null
  }
}

internal const val REPORT_MIME_TYPE = "application/zip"
