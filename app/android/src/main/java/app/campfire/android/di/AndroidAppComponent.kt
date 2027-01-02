// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.android.di

import android.app.Application
import android.os.Build
import app.campfire.android.BuildConfig
import app.campfire.common.di.SharedAppComponent
import app.campfire.core.ComponentActivityPlugin
import app.campfire.core.app.ApplicationInfo
import app.campfire.core.app.BuildCommit
import app.campfire.core.app.Flavor
import app.campfire.core.di.AppScope
import app.campfire.logging.FileLogging
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

@DependencyGraph(AppScope::class)
interface AndroidAppComponent : SharedAppComponent {

  val componentActivityPlugins: Set<ComponentActivityPlugin>

  @Suppress("DEPRECATION")
  @SingleIn(AppScope::class)
  @Provides
  fun provideApplicationInfo(application: Application): ApplicationInfo {
    val packageInfo = application.packageManager.getPackageInfo(application.packageName, 0)

    return ApplicationInfo(
      packageName = application.packageName,
      debugBuild = BuildConfig.DEBUG,
      flavor = when (BuildConfig.FLAVOR) {
        "standard" -> Flavor.Standard
        "foss" -> Flavor.Foss
        "beta" -> Flavor.Beta
        else -> Flavor.Alpha
      },
      versionName = packageInfo.versionName ?: "unknown",
      versionCode = packageInfo.versionCode,
      osName = "Android",
      osVersion = Build.VERSION.SDK_INT.toString(),
      manufacturer = Build.MANUFACTURER,
      model = Build.MODEL,
      sdkVersion = Build.VERSION.SDK_INT,
      osRelease = Build.VERSION.RELEASE,
      buildCommit = BuildCommit.fromBuildConfig(
        BuildConfig.COMMIT_TIME,
        BuildConfig.COMMIT_SHA,
        BuildConfig.COMMIT_SUBJECT,
      ),
    )
  }

  @DependencyGraph.Factory
  fun interface Factory {
    /**
     * @param fileLogging the app's log file, created by the application before this graph so
     *   it can collect while the graph is built
     */
    fun create(
      @Provides application: Application,
      @Provides fileLogging: FileLogging,
    ): AndroidAppComponent
  }
}
