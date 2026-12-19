// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.widgets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.campfire.core.di.AppScope
import app.campfire.core.navigation.DeepLink
import app.campfire.core.time.FatherTime
import app.campfire.widgets.actions.WidgetActions
import app.campfire.widgets.snapshot.WidgetLinks
import app.campfire.widgets.snapshot.WidgetTimelines
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Implemented in Swift (`iOSApp.swift`), where WidgetKit lives. */
interface SystemWidgetsHost {
  fun reloadTimelines()
}

/**
 * The app's end of its Home Screen and Lock Screen widgets: tells the system to redraw them, and
 * takes the links they open the app with.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class SystemWidgets(
  private val fatherTime: FatherTime,
) : WidgetTimelines {

  var host: SystemWidgetsHost? = null

  /** What the last link asked to be shown. Compose reads this, so it is only set on the main thread. */
  internal var deepLink: DeepLink by mutableStateOf(DeepLink.None)
    private set

  private val scope = MainScope()
  private var followUp: Job? = null

  /**
   * WidgetKit drops a reload asked for while it is still handling the last one, which would leave
   * the widgets showing the first of two quick changes. So each reload is followed by another once
   * things have been quiet for [FOLLOW_UP_DELAY].
   */
  override fun reload() {
    scope.launch {
      host?.reloadTimelines()
      followUp?.cancel()
      followUp = launch {
        delay(FOLLOW_UP_DELAY)
        host?.reloadTimelines()
      }
    }
  }

  /** Called from Swift with a URL the app was opened with. Returns false for one that isn't a widget's. */
  fun open(url: String): Boolean {
    deepLink = WidgetLinks.parse(url, nonce = fatherTime.nowInEpochMillis()) ?: return false
    return true
  }

  private companion object {
    val FOLLOW_UP_DELAY = 1500.milliseconds
  }
}

/** Called from Swift when a widget's button is pressed (`PlaybackIntents.swift`). */
suspend fun performWidgetAction(action: String): Boolean = WidgetActions.perform(action)
