// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.interop.LocalUIViewController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.window.ComposeUIViewController
import app.campfire.audioplayer.ui.cast.LocalAudioRoutePicker
import app.campfire.common.compose.glass.LocalGlassFactory
import app.campfire.common.compose.icons.LocalPlatformSymbols
import app.campfire.common.compose.layout.platformUsesWideRail
import app.campfire.common.compose.widgets.pagebar.LocalSystemPageBarState
import app.campfire.common.compose.window.LocalWindowScreenLauncher
import app.campfire.common.compose.window.WindowScreenLauncher
import app.campfire.common.root.CampfireContent
import app.campfire.common.root.WindowScreenContent
import app.campfire.common.root.ui.LocalTabletopFold
import app.campfire.ios.glass.HazeGlassFactory
import app.campfire.ios.icons.SfSymbols
import app.campfire.ios.navigation.SystemFold
import app.campfire.ios.navigation.SystemPageBar
import app.campfire.ios.navigation.SystemTabBar
import app.campfire.ios.widgets.SystemWidgets
import app.campfire.ui.navigation.bar.LocalSystemTabBarState
import dev.zacsweers.metro.Inject
import platform.Foundation.NSURL
import platform.SafariServices.SFSafariViewController
import platform.UIKit.UIViewController

@Inject
class CampfireUiViewController(
  private val campfireContent: CampfireContent,
  private val windowScreenContent: WindowScreenContent,
  private val systemTabBar: SystemTabBar,
  private val systemPageBar: SystemPageBar,
  private val systemFold: SystemFold,
  private val systemWidgets: SystemWidgets,
) {
  operator fun invoke(): UIViewController = createUiViewController(
    campfireContent,
    windowScreenContent,
    systemTabBar,
    systemPageBar,
    systemFold,
    systemWidgets,
  )
}

private fun createUiViewController(
  campfireContent: CampfireContent,
  windowScreenContent: WindowScreenContent,
  systemTabBar: SystemTabBar,
  systemPageBar: SystemPageBar,
  systemFold: SystemFold,
  systemWidgets: SystemWidgets,
): UIViewController = ComposeUIViewController {
  val uiViewController = LocalUIViewController.current

  // URLs open in an in-app Safari sheet rather than handing off to the Safari app, which is
  // what the platform's default handler would do.
  val uriHandler = remember(uiViewController) {
    object : UriHandler {
      override fun openUri(uri: String) {
        val safari = SFSafariViewController(NSURL(string = uri))
        uiViewController.presentViewController(safari, animated = true, completion = null)
      }
    }
  }

  val windowScreenLauncher = remember(uiViewController) {
    WindowScreenLauncher { screen ->
      val window = WindowScreenViewController(screen, windowScreenContent)
      uiViewController.presentViewController(window, animated = true, completion = null)
    }
  }

  val airPlayPicker = remember(uiViewController) { AirPlayPicker(uiViewController.view) }

  systemTabBar.UpdateHostEffect()
  systemPageBar.UpdateHostEffect()

  val systemTabBarState = systemTabBar.stateOrNull
  CompositionLocalProvider(
    LocalSystemTabBarState provides systemTabBarState,
    LocalSystemPageBarState provides systemPageBar.stateOrNull,
    // Swift only attaches a tab bar where iOS draws its own bars as glass, and only on iPhone
    LocalGlassFactory provides HazeGlassFactory.takeIf { systemTabBarState != null || platformUsesWideRail },
    LocalPlatformSymbols provides SfSymbols,
    LocalTabletopFold provides systemFold.tabletopFold,
    LocalAudioRoutePicker provides airPlayPicker,
    LocalUriHandler provides uriHandler,
    LocalWindowScreenLauncher provides windowScreenLauncher,
  ) {
    campfireContent(
      { /* No-Op */ },
      systemWidgets.deepLink,
      Modifier,
    )
  }
}

private fun ViewConfiguration.withTouchSlop(
  touchSlop: Float,
): ViewConfiguration = object : ViewConfiguration by this {
  override val touchSlop: Float = touchSlop
}
