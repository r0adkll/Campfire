// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

@file:OptIn(ExperimentalSharedTransitionApi::class)

package app.campfire.common.root.ui

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import app.campfire.account.ui.picker.AccountPickerResult
import app.campfire.account.ui.picker.showAccountPicker
import app.campfire.account.ui.switcher.AccountSwitcher
import app.campfire.account.ui.switcher.AccountSwitcherUiEvent
import app.campfire.account.ui.switcher.RailAccountSwitcher
import app.campfire.analytics.Analytics
import app.campfire.analytics.events.ActionEvent
import app.campfire.analytics.events.ScreenType
import app.campfire.analytics.events.ScreenViewEvent
import app.campfire.common.compose.LocalFloatingNavigationInset
import app.campfire.common.compose.LocalWindowSizeClass
import app.campfire.common.compose.back.OverlayPriorityBackHandler
import app.campfire.common.compose.extensions.shouldUseDarkColors
import app.campfire.common.compose.layout.AdaptiveCampfireLayout
import app.campfire.common.compose.layout.LocalSnackBarHost
import app.campfire.common.compose.layout.LocalWorkspacePreview
import app.campfire.common.compose.layout.WorkspacePreview
import app.campfire.common.compose.layout.isLandscapePhone
import app.campfire.common.compose.layout.isSupportingPaneEnabled
import app.campfire.common.compose.layout.usesBottomPlaybackBar
import app.campfire.common.compose.offline.BackOnlineSnackbarEffect
import app.campfire.common.compose.scroll.LocalUserScrollTracker
import app.campfire.common.compose.scroll.rememberUserScrollTracker
import app.campfire.common.compose.session.LocalHasPlaybackSession
import app.campfire.common.compose.session.LocalPlayerDocked
import app.campfire.common.compose.session.PlaybackBarAwareDecoration
import app.campfire.common.compose.theme.CampfireTheme
import app.campfire.common.compose.util.LocalThemeDispatcher
import app.campfire.common.compose.util.ThemeDispatcher
import app.campfire.common.compose.util.withDensity
import app.campfire.common.compose.widgets.CoverAspectRatios
import app.campfire.common.compose.widgets.LibraryItemActionsFactory
import app.campfire.common.compose.widgets.LocalCoverAspectRatios
import app.campfire.common.compose.widgets.LocalItemCardMarquee
import app.campfire.common.compose.widgets.LocalLibraryItemActions
import app.campfire.common.compose.widgets.pagebar.LocalSystemPageBarState
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState
import app.campfire.common.compose.window.LocalWindowScreenLauncher
import app.campfire.common.di.UserComponent
import app.campfire.common.navigator.HomeNavigator
import app.campfire.common.navigator.OpenUrlNavigator
import app.campfire.common.navigator.WindowScreenInterceptor
import app.campfire.common.navigator.WorkspaceScreenInterceptor
import app.campfire.common.root.automation.AutomationScreens
import app.campfire.common.screens.BaseScreen
import app.campfire.common.screens.DetailScreen
import app.campfire.common.screens.EmptyScreen
import app.campfire.common.screens.LoginScreen
import app.campfire.common.screens.WorkspaceScreen
import app.campfire.core.Platform
import app.campfire.core.currentPlatform
import app.campfire.core.extensions.fluentIf
import app.campfire.core.logging.bark
import app.campfire.core.navigation.DeepLink
import app.campfire.core.session.requiredUserId
import app.campfire.discover.api.screen.UpcomingScreen
import app.campfire.libraries.api.screen.LibraryItemScreen
import app.campfire.network.reachability.WorkOffline
import app.campfire.search.api.ui.LocalSearchEventHandler
import app.campfire.search.api.ui.SearchResultNavEvent
import app.campfire.search.api.ui.goToSearchEvent
import app.campfire.sessions.ui.PlaybackBottomBar
import app.campfire.sessions.ui.playback.CampfirePlaybackBar
import app.campfire.sessions.ui.player.DedicatedPlayer
import app.campfire.settings.api.LayoutSettings
import app.campfire.settings.api.LibraryViewSettings
import app.campfire.settings.api.ThemeSettings
import app.campfire.ui.navigation.bar.CampfireNavigationBar
import app.campfire.ui.navigation.bar.LocalNavigationBarState
import app.campfire.ui.navigation.bar.LocalSystemTabBarState
import app.campfire.ui.navigation.bar.SystemNavigationBar
import app.campfire.ui.navigation.bar.rememberCampfireNavigationBarState
import app.campfire.ui.navigation.drawer.CampfireDrawer
import app.campfire.ui.navigation.rail.CampfireNavigationRail
import app.campfire.ui.navigation.rail.CampfireWideNavigationRail
import app.campfire.ui.theming.api.AppThemeRepository
import app.campfire.ui.theming.api.ThemeManager
import app.campfire.ui.theming.api.colorScheme
import app.campfire.updates.AppUpdates
import app.campfire.updates.OpenedBuildSheet
import campfire.app.common.generated.resources.Res
import campfire.app.common.generated.resources.empty_supporting_pane_message
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.backstack.rememberSaveableBackStack
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.LocalCircuit
import com.slack.circuit.foundation.NavigableCircuitContent
import com.slack.circuit.foundation.animation.AnimatedNavDecoration
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.foundation.rememberDefaultCircuitSaver
import com.slack.circuit.overlay.rememberOverlayHost
import com.slack.circuit.retained.rememberRetainedSaveable
import com.slack.circuit.runtime.ExperimentalCircuitApi
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.sharedelements.SharedElementTransitionLayout
import com.slack.circuitx.gesturenavigation.GestureNavigationDecorationFactory
import com.slack.circuitx.navigation.intercepting.NavigationEventListener
import com.slack.circuitx.navigation.intercepting.NavigationInterceptor
import com.slack.circuitx.navigation.intercepting.rememberInterceptingNavigator
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LoggedInWindow(
  userComponent: UserComponent,
  onRootPop: () -> Unit,
  deepLink: DeepLink,
  themeSettings: ThemeSettings,
  libraryViewSettings: LibraryViewSettings,
  layoutSettings: LayoutSettings,
  themeManager: ThemeManager,
  themeRepository: AppThemeRepository,
  appUpdates: AppUpdates,
  modifier: Modifier = Modifier,
) {
  val backStack = key(userComponent.currentUserSession) {
    rememberSaveableBackStack(userComponent.rootScreen(), circuitSaver = rememberDefaultCircuitSaver())
  }

  val baseNavigator = key(userComponent.currentUserSession) { rememberCircuitNavigator(backStack) { onRootPop() } }
  val navigator = rememberInterceptingNavigator(
    navigator = baseNavigator,
    interceptors = rememberWindowScreenInterceptors(),
    eventListeners = userComponent.navigationEventListeners,
  )

  ConnectLinkEffect(deepLink, userComponent.connectLinkInbox, navigator)

  // Debug-only automation deep links that need user-scoped dependencies
  LaunchedEffect(deepLink, userComponent) {
    val automation = userComponent.automationDeepLinks
    when (deepLink) {
      is DeepLink.Setup -> deepLink.libraryName?.let { automation.selectLibrary(it) }
      is DeepLink.Play -> automation.play(deepLink.libraryItemId)
      is DeepLink.StopPlayback -> automation.stopPlayback()
      else -> Unit
    }
  }

  // Only whether there is a session: its position changes on every player tick, and anything this
  // root reads recomposes with it
  val hasPlaybackSession by remember(userComponent) {
    userComponent.sessionsRepository.observePlayingItem()
      .map { it != null }
      .distinctUntilChanged()
  }.collectAsState(false)

  // Each library's cover shape, so covers anywhere are drawn the way the server's library settings say
  val coverAspectRatios by remember(userComponent) {
    userComponent.libraryRepository.observeAllLibraries(refresh = false)
      .map(CoverAspectRatios::of)
      .distinctUntilChanged()
  }.collectAsState(CoverAspectRatios())

  val uriHandler = LocalUriHandler.current
  val urlNavigator: Navigator = remember(navigator, uriHandler) {
    OpenUrlNavigator(navigator, uriHandler)
  }

  // Remember an instance of the theme dispatcher
  val themeManagerDispatcher = remember {
    ThemeDispatcher { key, imageBitmap ->
      themeManager.enqueue(
        key = key,
        image = imageBitmap,
      )
    }
  }

  val appTheme by remember {
    themeRepository.observeCurrentAppTheme()
  }.collectAsState()

  CircuitCompositionLocals(userComponent.circuit) {
    CampfireTheme(
      colorScheme = { colorScheme(appTheme) },
      useDarkColors = themeSettings.shouldUseDarkColors(),
    ) {
      // Observe here and wire as composition local to avoid N-number of parameter
      // burials to wire all usages of this component
      val itemCardMarqueeEnabled by remember {
        libraryViewSettings.observeLibraryItemMarqueeEnabled()
      }.collectAsState()

      val supportingPaneWidth by remember {
        layoutSettings.observeSupportingPaneWidth()
      }.collectAsState()

      // Watches every list beneath the layout for the user scrolling, so card marquees can hold
      // still until it settles
      val userScrollTracker = rememberUserScrollTracker()

      CompositionLocalProvider(
        LocalHasPlaybackSession provides hasPlaybackSession,
        LocalUserScrollTracker provides userScrollTracker,
        LocalThemeDispatcher provides themeManagerDispatcher,
        LocalItemCardMarquee provides itemCardMarqueeEnabled,
        LocalCoverAspectRatios provides coverAspectRatios,
      ) {
        // A half-open foldable on a table gives the app only the region above the hinge, and
        // the player the region below. Everything under here — navigation type, pane routing,
        // the adaptive layout — is sized to that upper region alone. With nothing playing there
        // is no player to dock, so the app keeps the whole screen.
        val tabletopSplit = rememberTabletopSplit()?.takeIf { hasPlaybackSession }

        // The entire Compose hierarchy under this should be keyed and
        // unique per-user.
        key(userComponent.currentUserSession.requiredUserId) {
          // The app's own snackbar, so screens tell what an action did without passing it through
          // their state, such as how a rescan went
          val snackbarHostState = remember { SnackbarHostState() }
          CompositionLocalProvider(
            LocalWindowSizeClass provides (tabletopSplit?.topSizeClass ?: LocalWindowSizeClass.current),
            LocalPlayerDocked provides (tabletopSplit != null),
            LocalSnackBarHost provides snackbarHostState,
          ) {
            LoggedInUi(
              backstack = backStack,
              navigator = urlNavigator,
              navigationEventListeners = userComponent.navigationEventListeners,
              deepLink = deepLink,
              workOffline = userComponent.workOffline,
              supportingPaneWidth = supportingPaneWidth.takeIf { it > 0f }?.dp,
              onSupportingPaneWidthChange = { layoutSettings.supportingPaneWidth = it.value },
              tabletopSplit = tabletopSplit,
              libraryItemActionsFactory = userComponent.libraryItemActionsFactory,
              modifier = modifier.nestedScroll(userScrollTracker.nestedScrollConnection),
            )
          }
        }
      }

      OpenedBuildSheet(appUpdates)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LoggedInUi(
  backstack: SaveableBackStack,
  navigator: Navigator,
  navigationEventListeners: ImmutableList<NavigationEventListener>,
  deepLink: DeepLink,
  workOffline: WorkOffline,
  supportingPaneWidth: Dp?,
  onSupportingPaneWidthChange: (Dp) -> Unit,
  libraryItemActionsFactory: LibraryItemActionsFactory,
  modifier: Modifier = Modifier,
  /** Non-null while the device is half-open on a table; the player then docks below the hinge. */
  tabletopSplit: TabletopSplit? = null,
) {
  val coroutineScope = rememberCoroutineScope()
  val windowSizeClass = LocalWindowSizeClass.current

  LaunchedEffect(windowSizeClass) {
    bark {
      "$windowSizeClass"
    }
  }

  val rootScreen by remember(backstack) {
    derivedStateOf { backstack.last().screen }
  }

  val currentPresentation by remember(backstack) {
    derivedStateOf {
      (backstack.topRecord?.screen as? BaseScreen)?.presentation
    }
  }

  // The section the drawer should highlight: the top-most screen that isn't a detail
  // screen. Drawer destinations are pushed on phones and reset on desktop, so the root
  // of the back stack alone doesn't describe where the user is.
  val currentSectionScreen by remember(backstack) {
    derivedStateOf {
      backstack.firstOrNull { it.screen !is DetailScreen }?.screen ?: backstack.last().screen
    }
  }

  val detailBackStack = rememberSaveableBackStack(EmptyScreen(stringResource(Res.string.empty_supporting_pane_message)))
  val baseDetailNavigator = rememberCircuitNavigator(detailBackStack) { /* Do Nothing */ }
  val windowScreenInterceptors = rememberWindowScreenInterceptors()
  val detailNavigator = rememberInterceptingNavigator(
    navigator = baseDetailNavigator,
    interceptors = remember(windowScreenInterceptors, navigator) {
      windowScreenInterceptors + WorkspaceScreenInterceptor(navigator)
    },
    eventListeners = navigationEventListeners,
    enableBackHandler = false,
  )

  val workspace by remember(backstack) {
    derivedStateOf { backstack.topRecord?.screen as? WorkspaceScreen }
  }
  // Whether the open workspace has put away the preview beside it for now
  val workspacePreview = remember { WorkspacePreview() }

  // If the user is switching between form factors, i.e. opening/closing a foldable
  // then we'll want to re-orientate the root and detail back stacks so the content
  // isn't rendered oddly.
  // FIXME: Handle deep links in coordination with this bit
  LaunchedEffect(windowSizeClass.isSupportingPaneEnabled, deepLink) {
    if (windowSizeClass.isSupportingPaneEnabled) {
      val detailScreens = backstack.popUntil { it.screen !is DetailScreen }
      detailScreens.asReversed().forEach {
        detailBackStack.push(it)
      }

      // A workspace opened on the narrower window has no preview beside it yet
      val preview = workspace?.preview
      if (preview != null && detailBackStack.topRecord?.screen is EmptyScreen) {
        detailBackStack.push(preview)
      }

      when (deepLink) {
        // Guarded because the mini-player hands the same item over with a fresh nonce on every
        // tap, and a repeat tap should surface that screen rather than stack a second copy.
        is DeepLink.ItemDetail -> {
          val screen = detailBackStack.topRecord?.screen as? LibraryItemScreen
          if (screen?.libraryItemId != deepLink.libraryItemId) {
            detailBackStack.push(LibraryItemScreen(deepLink.libraryItemId))
          }
        }
        else -> Unit
      }
    } else if (workspace == null) {
      val detailScreens = detailBackStack.popUntil { it.screen is EmptyScreen }
      detailScreens.asReversed().forEach {
        backstack.push(it)
      }

      when (deepLink) {
        is DeepLink.ItemDetail -> {
          val screen = backstack.topRecord?.screen as? LibraryItemScreen
          if (screen?.libraryItemId != deepLink.libraryItemId) {
            backstack.push(LibraryItemScreen(deepLink.libraryItemId))
          }
        }
        else -> Unit
      }
    }
  }

  // Screens wait where they are while a workspace is open, rather than cover it, and move once it
  // closes: folded, the pane's screens come over to the main stack; unfolded, detail screens left
  // under the workspace go to the pane, unless it already shows them as the workspace's preview
  LaunchedEffect(windowSizeClass.isSupportingPaneEnabled, workspace == null) {
    if (workspace != null) return@LaunchedEffect
    if (windowSizeClass.isSupportingPaneEnabled) {
      val detailScreens = backstack.popUntil { it.screen !is DetailScreen }
      detailScreens.asReversed().forEach {
        if (detailBackStack.topRecord?.screen != it.screen) detailBackStack.push(it)
      }
    } else {
      val detailScreens = detailBackStack.popUntil { it.screen is EmptyScreen }
      detailScreens.asReversed().forEach {
        backstack.push(it)
      }
    }
  }

  val detailRootScreen by remember(detailBackStack) {
    derivedStateOf { detailBackStack.topRecord?.screen }
  }

  val overlayHost = rememberOverlayHost()

  val homeNavigator = remember(navigator, windowSizeClass) {
    HomeNavigator(
      windowSizeClass = windowSizeClass,
      rootNavigator = navigator,
      detailNavigator = detailNavigator,
    )
  }

  val drawerState = rememberDrawerState(DrawerValue.Closed)

  val snackbarHostState = LocalSnackBarHost.current
  BackOnlineSnackbarEffect(workOffline, snackbarHostState)
  LaunchedEffect(drawerState.currentValue) {
    if (drawerState.currentValue == DrawerValue.Open) {
      Analytics.send(ScreenViewEvent("Drawer", ScreenType.Overlay))
    }
  }

  var playbackBarExpanded by rememberRetainedSaveable { mutableStateOf(false) }

  // The docked player supersedes the sheet: folding the device with the sheet open collapses it,
  // and nothing can expand it again until the device is opened flat or closed.
  val isPlayerDocked = tabletopSplit != null
  LaunchedEffect(isPlayerDocked) {
    if (isPlayerDocked) playbackBarExpanded = false
  }

  // Scan notification tap-through: bring the Upcoming screen to the top of
  // whichever pane the root stack lives in (guarded so repeat taps don't pile
  // up copies).
  LaunchedEffect(deepLink) {
    if (deepLink is DeepLink.Upcoming && backstack.topRecord?.screen !is UpcomingScreen) {
      homeNavigator.goTo(UpcomingScreen)
    }
  }

  // Debug-only automation deep links: navigate to a named screen / open the full player
  LaunchedEffect(deepLink) {
    when (deepLink) {
      is DeepLink.Navigate -> {
        playbackBarExpanded = false
        val screen = AutomationScreens.resolve(deepLink)
        when {
          screen == null -> bark { "Automation: unknown screen '${deepLink.screen}'" }
          deepLink.screen in AutomationScreens.rootScreenNames -> {
            // Also close whatever the supporting pane is showing so the root is truly reset
            detailBackStack.popUntil { it.screen is EmptyScreen }
            homeNavigator.resetRoot(screen)
          }
          else -> homeNavigator.goTo(screen)
        }
      }
      is DeepLink.ExpandPlayer -> playbackBarExpanded = true
      is DeepLink.StopPlayback -> playbackBarExpanded = false
      else -> Unit
    }
  }

  // A single, deterministic back handler for all "chrome" back consumers. The order of the
  // `when` below *is* the priority — read top to bottom. Registered at PRIORITY_OVERLAY (via
  // OverlayPriorityBackHandler) so it always takes precedence over Circuit's main back stack
  // pop, regardless of composition order. Circuit still animates the pop when nothing here is
  // active.
  // A workspace in the main area is closed before the pane beside it, which only previews it
  val paneTakesBack = detailRootScreen !is EmptyScreen && workspace == null
  OverlayPriorityBackHandler(
    enabled = overlayHost.currentOverlayData != null ||
      playbackBarExpanded ||
      paneTakesBack,
    onBack = {
      when {
        overlayHost.currentOverlayData != null -> overlayHost.currentOverlayData?.finish(Unit)

        playbackBarExpanded -> {
          Analytics.send(ActionEvent("playback_bar", "collapsed", "back_handler"))
          playbackBarExpanded = false
        }

        paneTakesBack -> detailNavigator.pop()
      }
    },
  )

  // Shows the account picker and applies whatever the user chose to the switcher
  val pickAccount: suspend (eventSink: (AccountSwitcherUiEvent) -> Unit) -> Unit = { eventSink ->
    when (val result = overlayHost.showAccountPicker()) {
      AccountPickerResult.AddAccount -> homeNavigator.goTo(LoginScreen.Additional)
      is AccountPickerResult.SwitchAccount -> eventSink(AccountSwitcherUiEvent.SwitchAccount(result.server))
      is AccountPickerResult.ReauthenticateAccount -> homeNavigator.goTo(LoginScreen.ReAuthentication(result.server))
      else -> Unit
    }
  }

  // Search View wiring
  val navigationBarState = rememberCampfireNavigationBarState()

  // Where the system draws the tabs, it also draws over everything here, so they step aside for
  // whatever should cover them
  val isAppCovered = drawerState.targetValue == DrawerValue.Open || overlayHost.currentOverlayData != null
  val systemPageBar = LocalSystemPageBarState.current
  if (systemPageBar != null) {
    SideEffect {
      systemPageBar.visibleLayer = when {
        isAppCovered -> null
        playbackBarExpanded -> SystemPageBarState.Layer.Player
        else -> SystemPageBarState.Layer.Page
      }
    }
    DisposableEffect(systemPageBar) {
      onDispose { systemPageBar.visibleLayer = SystemPageBarState.Layer.Page }
    }
  }

  val systemTabBar = LocalSystemTabBarState.current
  if (systemTabBar != null) {
    SystemNavigationBar(
      tabBar = systemTabBar,
      hidden = currentPresentation?.hideBottomNav == true || playbackBarExpanded || isAppCovered,
      selectedNavigation = rootScreen,
      onNavigationSelected = { homeNavigator.resetRoot(it) },
      state = navigationBarState,
    )
  }

  val adaptiveLayout: @Composable (Modifier) -> Unit = { layoutModifier ->
    AdaptiveCampfireLayout(
      overlayHost = overlayHost,
      drawerState = drawerState,
      drawerEnabled = !playbackBarExpanded,
      // On iOS a swipe from the edge goes back, when there's something to go back to
      drawerSwipeEnabled = currentPlatform != Platform.IOS || backstack.size <= 1,

      drawerContent = {
        CampfireDrawer(
          currentScreen = currentSectionScreen,
          drawerState = drawerState,
          navigator = homeNavigator,
          accountSwitcher = {
            AccountSwitcher(
              onClick = { eventSink ->
                coroutineScope.launch {
                  launch {
                    drawerState.close()
                  }
                  pickAccount(eventSink)
                  drawerState.close()
                }
              },
            )
          },
        )
      },
      bottomBarNavigation = bottomBar@{
        if (systemTabBar != null) return@bottomBar

        val shouldHideNavBar = currentPresentation?.hideBottomNav == true || playbackBarExpanded

        LaunchedEffect(shouldHideNavBar) {
          with(navigationBarState) {
            updateShouldHide(shouldHideNavBar)
          }
        }

        CampfireNavigationBar(
          state = navigationBarState,
          selectedNavigation = rootScreen,
          onNavigationSelected = { homeNavigator.resetRoot(it) },
          modifier = Modifier.fillMaxWidth(),
        )
      },
      railNavigation = rail@{
        if (systemTabBar != null) return@rail

        CampfireNavigationRail(
          selectedNavigation = rootScreen,
          onNavigationSelected = { homeNavigator.resetRoot(it) },
          onMenuSelected = {
            coroutineScope.launch {
              drawerState.open()
            }
          },
          modifier = Modifier.fillMaxHeight(),
        )
      },
      wideRailNavigation = {
        CampfireWideNavigationRail(
          selectedNavigation = rootScreen,
          onNavigationSelected = { homeNavigator.resetRoot(it) },
          onOpenScreen = { homeNavigator.goTo(it) },
          accountContent = {
            RailAccountSwitcher(
              expanded = expanded,
              toggleLabel = toggleLabel,
              onToggle = onToggle,
              onSwitchAccount = { eventSink ->
                coroutineScope.launch {
                  pickAccount(eventSink)
                }
              },
            )
          },
          modifier = Modifier.fillMaxHeight(),
        )
      },

      content = {
        val searchEventHandler: (SearchResultNavEvent) -> Unit = remember(homeNavigator) {
          { event -> homeNavigator.goToSearchEvent(event) }
        }

        SharedElementTransitionLayout {
          CompositionLocalProvider(
            LocalSearchEventHandler provides searchEventHandler,
            LocalNavigationBarState provides navigationBarState,
          ) {
            val circuit = requireNotNull(LocalCircuit.current)
            NavigableCircuitContent(
              navigator = homeNavigator,
              backStack = backstack,
              // What NavigableCircuitContent builds from GestureNavigationDecorationFactory as a
              // decorator factory, wrapped so screens that hide the playback bar don't inset for
              // it. Building it here means opting into AnimatedNavDecoration's experimental API.
              decoration = remember(circuit) {
                @OptIn(ExperimentalCircuitApi::class)
                PlaybackBarAwareDecoration(
                  AnimatedNavDecoration(
                    animatedScreenTransforms = circuit.animatedScreenTransforms,
                    decoratorFactory = GestureNavigationDecorationFactory(),
                  ),
                )
              },
            )
          }
        }
      },
      // Where iOS draws the tabs, on iPhones, the player always fills the display
      playbackBarCoversPane = systemTabBar != null,
      playbackBarContent = { paneWidth ->
        when {
          // The docked player runs its own presenter. Keeping the sheet composed (just hidden)
          // beside it would run a second one, collecting the same session and player state.
          isPlayerDocked -> Unit

          !windowSizeClass.usesBottomPlaybackBar -> {
            val bottomSystemInset = withDensity {
              WindowInsets.navigationBars.asPaddingValues()
                .calculateBottomPadding().toPx()
            }

            // The bar moves over past navigation floating at the side, whole, rather than
            // squeezing its contents in beside it
            val floatingNavigationInset = LocalFloatingNavigationInset.current
            CompositionLocalProvider(LocalFloatingNavigationInset provides 0.dp) {
              CampfirePlaybackBar(
                enabled = currentPresentation?.hidePlaybackBar != true,
                expanded = playbackBarExpanded,
                onExpansionChange = {
                  Analytics.send(ActionEvent("playback_bar", if (it) "expanded" else "collapsed"))
                  playbackBarExpanded = it
                },
                navigator = homeNavigator,
                offset = {
                  if (!windowSizeClass.isSupportingPaneEnabled) {
                    val dy = navigationBarState.playbackBarOffset().roundToInt()
                    IntOffset(0, -dy)
                  } else {
                    IntOffset(0, -bottomSystemInset.fastRoundToInt())
                  }
                },
                fillsWindow = systemTabBar != null,
                collapsedModifier = if (systemTabBar != null) {
                  Modifier
                    .padding(end = paneWidth)
                    .widthIn(max = 500.dp)
                } else {
                  Modifier
                },
                modifier = Modifier
                  .align(Alignment.BottomStart)
                  .padding(start = floatingNavigationInset)
                  .fluentIf(systemTabBar == null) {
                    widthIn(
                      max = if (windowSizeClass.isLandscapePhone) {
                        700.dp
                      } else {
                        500.dp
                      },
                    ).fillMaxWidth()
                  },
              )
            }
          }

          else -> PlaybackBottomBar(
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      snackbarHost = {
        // Above the floating playback bar, which itself rides above the bottom navigation
        val isPlaying = LocalHasPlaybackSession.current && !windowSizeClass.usesBottomPlaybackBar
        val bottomSystemInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        SnackbarHost(
          hostState = snackbarHostState,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .offset {
              val barOffset = if (!windowSizeClass.isSupportingPaneEnabled) {
                navigationBarState.playbackBarOffset().roundToInt()
              } else {
                bottomSystemInset.roundToPx()
              }
              val playerHeight = if (isPlaying) FloatingPlaybackBarClearance.roundToPx() else 0
              IntOffset(0, -(barOffset + playerHeight))
            },
        )
      },
      showSupportingContent = detailRootScreen !is EmptyScreen,
      // Only the workspace the preview is beside can put it away
      hideSupportingContent = workspace != null && workspacePreview.isHidden,
      supportingContentWidth = supportingPaneWidth,
      onSupportingContentWidthChange = onSupportingPaneWidthChange,
      supportingContent = {
        SharedElementTransitionLayout {
          NavigableCircuitContent(
            navigator = detailNavigator,
            backStack = detailBackStack,
          )
        }
      },
      modifier = layoutModifier,
    )
  }

  // The actions a list's long press offers, which navigate from here
  val libraryItemActions = remember(libraryItemActionsFactory, homeNavigator) {
    libraryItemActionsFactory.create(homeNavigator)
  }
  CompositionLocalProvider(
    LocalLibraryItemActions provides libraryItemActions,
    LocalWorkspacePreview provides workspacePreview,
  ) {
    if (tabletopSplit != null) {
      TabletopSplitLayout(
        split = tabletopSplit,
        bottomContent = {
          DedicatedPlayer(
            onItemClick = { session ->
              homeNavigator.goTo(
                LibraryItemScreen(
                  libraryItemId = session.libraryItem.id,
                  episodeId = session.episodeId,
                ),
              )
            },
            modifier = Modifier.fillMaxSize(),
          )
        },
        modifier = modifier,
      ) {
        adaptiveLayout(Modifier.fillMaxSize())
      }
    } else {
      adaptiveLayout(modifier)
    }
  }
}

/** Room for the floating playback bar and its margin, so snackbars clear it. */
private val FloatingPlaybackBarClearance = 80.dp

/** Opens window screens in their own window, where the platform host provides one. */
@Composable
private fun rememberWindowScreenInterceptors(): List<NavigationInterceptor> {
  val launcher = LocalWindowScreenLauncher.current
  return remember(launcher) {
    listOfNotNull(launcher?.let(::WindowScreenInterceptor))
  }
}
