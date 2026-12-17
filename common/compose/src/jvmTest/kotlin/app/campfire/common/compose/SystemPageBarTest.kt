// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.runComposeUiTest
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.ArrowBack
import app.campfire.common.compose.icons.rounded.Close
import app.campfire.common.compose.icons.rounded.MoreVert
import app.campfire.common.compose.layout.ContentLayout
import app.campfire.common.compose.layout.LocalContentLayout
import app.campfire.common.compose.layout.LocalSupportingContentState
import app.campfire.common.compose.layout.SupportingContentState
import app.campfire.common.compose.widgets.NavigationBackButton
import app.campfire.common.compose.widgets.pagebar.LocalSystemPageBarState
import app.campfire.common.compose.widgets.pagebar.PageAction
import app.campfire.common.compose.widgets.pagebar.SystemPageActions
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState.Layer
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState.Placement
import com.slack.circuit.foundation.ProvideRecordLifecycle
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SystemPageBarTest {

  private val pageBar = SystemPageBarState()

  @Test
  fun `without a platform bar the page draws its own back button`() = runComposeUiTest {
    setContent { Page(pageBar = null) }
    onNodeWithContentDescription("Back").assertExists()
  }

  @Test
  fun `the platform bar takes the back button and gives it up with the page`() = runComposeUiTest {
    var isShown by mutableStateOf(true)
    var backs = 0
    setContent { if (isShown) Page(onBack = { backs++ }) }
    waitForIdle()

    onNodeWithContentDescription("Back").assertDoesNotExist()
    assertEquals(listOf(CampfireIcons.Rounded.ArrowBack), pageBar.navigation.map { it.icon })
    pageBar.navigation.single().onClick()
    assertEquals(1, backs)

    isShown = false
    waitForIdle()
    assertEquals(emptyList(), pageBar.navigation)
  }

  @Test
  fun `a page on its way out leaves the bar to the current one`() = runComposeUiTest {
    setContent {
      ProvideRecordLifecycle(isActive = true) { Actions("current") }
      ProvideRecordLifecycle(isActive = false) { Actions("leaving") }
    }
    waitForIdle()
    assertEquals(listOf("current"), pageBar.actions.map { it.label })
  }

  @Test
  fun `with the pane open a bar beside it goes to the pane`() = runComposeUiTest {
    pageBar.placement = Placement.End
    setContent {
      Page(paneState = SupportingContentState.Open)
      Page(layout = ContentLayout.Supporting, paneState = SupportingContentState.Open)
    }
    waitForIdle()

    // The main page keeps its own
    onNodeWithContentDescription("Back").assertExists()
    assertEquals(listOf(CampfireIcons.Rounded.Close), pageBar.navigation.map { it.icon })
  }

  @Test
  fun `with the pane open a bar across the top holds neither page's buttons`() = runComposeUiTest {
    pageBar.placement = Placement.Top
    setContent {
      Page(paneState = SupportingContentState.Open)
      Page(layout = ContentLayout.Supporting, paneState = SupportingContentState.Open)
    }
    waitForIdle()

    onNodeWithContentDescription("Back").assertExists()
    onNodeWithContentDescription("Close").assertExists()
    assertEquals(emptyList(), pageBar.navigation)
  }

  @Test
  fun `the player's buttons replace the page's while it covers it`() = runComposeUiTest {
    setContent {
      Actions("page")
      Actions("player", Layer.Player)
    }
    waitForIdle()
    assertEquals(listOf("page"), pageBar.actions.map { it.label })

    pageBar.visibleLayer = Layer.Player
    assertEquals(listOf("player"), pageBar.actions.map { it.label })

    pageBar.isPlayerCovered = true
    assertEquals(emptyList(), pageBar.actions)

    pageBar.visibleLayer = null
    assertEquals(emptyList(), pageBar.actions)
  }

  @Composable
  private fun Page(
    pageBar: SystemPageBarState? = this.pageBar,
    layout: ContentLayout = ContentLayout.Root,
    paneState: SupportingContentState = SupportingContentState.Closed,
    onBack: () -> Unit = {},
  ) {
    CompositionLocalProvider(
      LocalSystemPageBarState provides pageBar,
      LocalContentLayout provides layout,
      LocalSupportingContentState provides paneState,
    ) {
      NavigationBackButton(onClick = onBack)
    }
  }

  @Composable
  private fun Actions(label: String, layer: Layer = Layer.Page) {
    SystemPageActions(pageBar, listOf(PageAction(CampfireIcons.Rounded.MoreVert, label)), layer = layer)
  }
}
