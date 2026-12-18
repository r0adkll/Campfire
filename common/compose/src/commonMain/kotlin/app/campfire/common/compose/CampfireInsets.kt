// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.layout.ContentLayout
import app.campfire.common.compose.layout.LocalContentLayout
import app.campfire.common.compose.layout.LocalSupportingContentState
import app.campfire.common.compose.layout.NavigationType
import app.campfire.common.compose.layout.SupportingContentState
import app.campfire.common.compose.layout.navigationType
import app.campfire.common.compose.layout.usesBottomPlaybackBar
import app.campfire.common.compose.session.LocalHasPlaybackSession
import app.campfire.common.compose.session.LocalPlaybackBarHidden
import app.campfire.common.compose.session.LocalPlayerDocked
import app.campfire.common.compose.widgets.pagebar.LocalSystemPageBarState
import app.campfire.core.Platform
import app.campfire.core.currentPlatform

/**
 * Common set of window insets to use for Campfire scaffolds to adjust according to
 * display size and expected layouts as well as compensate for the visibility of
 * the session playback bar.
 */
val CampfireWindowInsets: WindowInsets
  @Composable get() {
    val windowSizeClass = LocalWindowSizeClass.current
    val hasSession = LocalHasPlaybackSession.current
    val contentLayout = LocalContentLayout.current

    // Inset content if the playback bar floats over it (rather than docking below it, being
    // replaced by a player of its own, or being hidden for this screen), the playback session is
    // live, and this content is not in the supporting pane.
    val floatingPlaybackBar = !windowSizeClass.usesBottomPlaybackBar &&
      !LocalPlayerDocked.current &&
      !LocalPlaybackBarHidden.current
    val playbackBarInsets = if (floatingPlaybackBar && hasSession && contentLayout == ContentLayout.Root) {
      WindowInsets(bottom = PlaybackBarInsetSize)
    } else {
      WindowInsets(0.dp)
    }

    return ScaffoldDefaults.contentWindowInsets
      .only(WindowInsetsSides.Vertical)
      .add(HorizontalSafeInsets)
      .add(playbackBarInsets)
  }

/**
 * The horizontal safe-area insets the calling content is responsible for.
 *
 * Only whatever actually touches a window edge should inset for it. The navigation rail or
 * permanent drawer owns the leading edge whenever one is shown, the supporting pane owns the
 * trailing edge whenever it is open, and the root content owns whichever edge neither covers.
 * Applying the window's full horizontal insets everywhere instead leaves a gap between the root
 * content and the pane beside it, and pads the pane away from an edge it never touches.
 */
internal val HorizontalSafeInsets: WindowInsets
  @Composable get() {
    val sides = when (LocalContentLayout.current) {
      // The pane hangs off the trailing edge, with the root content and rail between it and the
      // leading one.
      ContentLayout.Supporting -> WindowInsetsSides.End
      ContentLayout.Root -> {
        // Where the platform draws the navigation there's no rail, whatever the window's size
        val floatingNavigation = LocalFloatingNavigationInset.current
        val navigationOwnsStart = LocalSystemPageBarState.current == null &&
          floatingNavigation == 0.dp &&
          LocalWindowSizeClass.current.navigationType != NavigationType.BottomNavigation
        val paneOwnsEnd = LocalSupportingContentState.current == SupportingContentState.Open
        // Navigation floating over the content takes its room on top of the window's own inset
        val floatingInsets = WindowInsets(left = floatingNavigation)
        when {
          navigationOwnsStart && paneOwnsEnd -> return WindowInsets(0.dp)
          navigationOwnsStart -> WindowInsetsSides.End
          paneOwnsEnd -> return horizontalSafeInsets(WindowInsetsSides.Start).add(floatingInsets)
          else -> return horizontalSafeInsets(WindowInsetsSides.Horizontal).add(floatingInsets)
        }
      }
    }

    return horizontalSafeInsets(sides)
  }

/**
 * How far navigation floating over the root content reaches in from the leading edge, for that
 * content to keep clear of while still drawing beneath it. Zero wherever navigation sits beside
 * the content instead.
 */
val LocalFloatingNavigationInset = compositionLocalOf { 0.dp }

// Union rather than add, so a cutout that overlaps the system bars is only counted once.
@Composable
private fun horizontalSafeInsets(sides: WindowInsetsSides): WindowInsets = WindowInsets.systemBars
  .union(WindowInsets.displayCutout)
  .only(sides)

/**
 * The sides of the screen iOS keeps for itself: the notch in landscape, and on the iPhone Duo the
 * clock and tab bar, which iOS stacks along one edge. Like [HorizontalSafeInsets], only the sides
 * the calling content touches count. Always zero on other platforms.
 */
val SystemSideInsets: WindowInsets
  @Composable get() = if (currentPlatform == Platform.IOS) HorizontalSafeInsets else WindowInsets(0.dp)

/** [SystemSideInsets] for the supporting pane, for laying it out from outside. */
internal val SupportingPaneSideInsets: WindowInsets
  @Composable get() = if (currentPlatform == Platform.IOS) {
    horizontalSafeInsets(WindowInsetsSides.End)
  } else {
    WindowInsets(0.dp)
  }

/**
 * Insets for a top app bar that scrolls away with its content. Apply them as content padding, so the
 * bar collapses past the status bar rather than stopping under it.
 */
val ScrollingTopAppBarInsets: WindowInsets
  @Composable get() = if (LocalSupportingPaneFloats.current) {
    SystemSideInsets
  } else {
    WindowInsets.statusBars.add(SystemSideInsets)
  }

/**
 * Whether the calling content is in a supporting pane that floats clear of the status bar, which
 * leaves it nothing at the top to keep out from under.
 */
val LocalSupportingPaneFloats = compositionLocalOf { false }

/**
 * Where floating navigation says it has opened over the content, by setting what closes it again:
 * a tap on the content then does that.
 */
@Stable
class FloatingNavigationOverlay {
  var onDismiss: (() -> Unit)? by mutableStateOf(null)
}

/** Null where the navigation doesn't float. */
val LocalFloatingNavigationOverlay = compositionLocalOf<FloatingNavigationOverlay?> { null }

/**
 * The bottom edge of the system navigation bar, which the in-app navigation bar already draws over.
 *
 * Screens that sit behind the in-app bar exclude this from their content insets so the two don't
 * stack. Excluding [WindowInsets.navigationBars] outright would also drop the *side* inset the
 * system bar takes in landscape with three-button navigation, leaving content under it.
 */
val OverlappedNavigationBarInsets: WindowInsets
  @Composable get() = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)

private val PlaybackBarInsetSize = 56.dp + 32.dp
