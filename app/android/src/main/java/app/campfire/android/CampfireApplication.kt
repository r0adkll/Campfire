// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.android

import android.app.Application
import android.os.Build
import android.os.Process
import android.util.Log
import androidx.compose.runtime.Composer
import androidx.compose.runtime.tooling.ComposeStackTraceMode
import app.campfire.android.di.AndroidAppComponent
import app.campfire.android.logging.AndroidBark
import app.campfire.core.di.ComponentHolder
import app.campfire.core.logging.Heartwood
import app.campfire.core.logging.LogRedaction
import app.campfire.logging.FileLogging
import app.campfire.logging.installCrashDrain
import app.campfire.tracing.DiTraceSections
import app.campfire.tracing.Trace
import app.campfire.tracing.trace
import dev.zacsweers.metro.createGraphFactory
import kotlinx.io.files.Path

class CampfireApplication : Application() {

  override fun onCreate() = Trace.trace("CampfireApplication.onCreate") {
    super.onCreate()
    if (BuildConfig.DEBUG) {
      // Local logcat only — keep raw URLs readable for development.
      LogRedaction.enabled = false
      Heartwood.grow(AndroidBark())
    }

    // A log of our own that other apps' logcat floods can't evict: always on in debug builds,
    // and in release builds once the user turns it on in settings. Started before the graph is
    // built so startup lines land in it too.
    val fileLogging = createFileLogging().also { it.restore() }

    // Create application component
    val component = Trace.trace(DiTraceSections.APP_GRAPH) {
      createGraphFactory<AndroidAppComponent.Factory>().create(this, fileLogging).also {
        ComponentHolder.components += it
      }
    }

    // Call startup initializers
    component.startupInitializer.initialize()

    // Enable more useful compose stack traces in crashes
    Composer.setDiagnosticStackTraceMode(ComposeStackTraceMode.Auto)
  }

  private fun createFileLogging(): FileLogging = FileLogging(
    directory = Path(filesDir.path, "logs"),
    alwaysOn = BuildConfig.DEBUG,
    header = {
      buildString {
        append("Campfire ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}, ${BuildConfig.FLAVOR}")
        BuildConfig.COMMIT_SHA.takeIf { it.isNotEmpty() }?.let { append(", ").append(it.take(10)) }
        append(") · ${Build.MANUFACTURER} ${Build.MODEL}")
        append(" · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        append(" · pid ${Process.myPid()}")
      }
    },
    // Through android.util.Log, not Heartwood: the file is the thing that's failing.
    onWriteError = { Log.w("FileBark", "Writing the log file failed; retrying on the next line", it) },
  ).also { it.installCrashDrain() }
}
