// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.expanded.composables

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.DeleteSweep
import app.campfire.common.compose.icons.rounded.QueueMusic
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PlayerSideActionsTest {

  private val pageBar = SystemPageBarState().apply {
    placement = SystemPageBarState.Placement.End
    visibleLayer = SystemPageBarState.Layer.Player
  }

  @Test
  fun `without a queue there is nothing for the bar`() = runComposeUiTest {
    setContent {
      PlayerSideActions(pageBar, hasQueue = false, showQueue = false, onShowQueueChange = {}, onClearQueue = {})
    }
    waitForIdle()
    assertEquals(emptyList(), pageBar.actions)
  }

  @Test
  fun `the queue toggle sits in the bar and shows as on while the queue does`() = runComposeUiTest {
    var showQueue by mutableStateOf(false)
    setContent {
      PlayerSideActions(
        pageBar = pageBar,
        hasQueue = true,
        showQueue = showQueue,
        onShowQueueChange = { showQueue = it },
        onClearQueue = {},
      )
    }
    waitForIdle()

    assertEquals(listOf(CampfireIcons.Rounded.QueueMusic), pageBar.actions.map { it.icon })
    assertFalse(pageBar.actions.single().isSelected)

    pageBar.actions.single().onClick()
    waitForIdle()
    assertTrue(showQueue)
    assertEquals(
      listOf(CampfireIcons.Rounded.QueueMusic, CampfireIcons.Rounded.DeleteSweep),
      pageBar.actions.map { it.icon },
    )
    assertTrue(pageBar.actions.first().isSelected)

    pageBar.actions.first().onClick()
    waitForIdle()
    assertFalse(showQueue)
  }

  @Test
  fun `clearing the queue asks first from a menu`() = runComposeUiTest {
    var clears = 0
    setContent {
      PlayerSideActions(
        pageBar = pageBar,
        hasQueue = true,
        showQueue = true,
        onShowQueueChange = {},
        onClearQueue = { clears++ },
      )
    }
    waitForIdle()

    val clear = pageBar.actions.last()
    clear.onClick()
    assertEquals(0, clears)

    val confirm = clear.menu.single()
    assertTrue(confirm.isDestructive)
    confirm.onClick()
    assertEquals(1, clears)
  }

  @Test
  fun `a queue that empties while showing takes its buttons with it`() = runComposeUiTest {
    var hasQueue by mutableStateOf(true)
    setContent {
      PlayerSideActions(pageBar, hasQueue = hasQueue, showQueue = true, onShowQueueChange = {}, onClearQueue = {})
    }
    waitForIdle()
    assertEquals(2, pageBar.actions.size)

    hasQueue = false
    waitForIdle()
    assertEquals(emptyList(), pageBar.actions)
  }
}
