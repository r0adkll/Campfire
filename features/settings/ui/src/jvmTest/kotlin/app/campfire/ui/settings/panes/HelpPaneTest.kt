// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.settings.panes

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.window.core.layout.WindowSizeClass
import app.campfire.common.compose.LocalWindowSizeClass
import app.campfire.common.compose.layout.ContentLayout
import app.campfire.common.compose.layout.LocalContentLayout
import app.campfire.common.compose.theme.CampfireTheme
import app.campfire.common.compose.toast.LocalToast
import app.campfire.core.toast.Toast
import app.campfire.core.toast.ToastHandle
import app.campfire.ui.settings.DiagnosticsInfo
import app.campfire.ui.settings.HelpAction
import app.campfire.ui.settings.HelpSettingsInfo
import app.campfire.ui.settings.ReportNotice
import app.campfire.ui.settings.SettingsUiEvent
import app.campfire.ui.settings.SettingsUiEvent.HelpSettingEvent
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class HelpPaneTest {

  private val events = mutableListOf<SettingsUiEvent>()
  private val toasts = mutableListOf<String>()
  private var helpSettings by mutableStateOf(HelpSettingsInfo())

  private fun diagnostics(
    logsEnabled: Boolean = false,
    logsAlwaysOn: Boolean = false,
    logsRedacted: Boolean = true,
    logSizeBytes: Long = 0L,
    canShareReport: Boolean = false,
  ) = DiagnosticsInfo(
    logsEnabled = logsEnabled,
    logsAlwaysOn = logsAlwaysOn,
    logsRedacted = logsRedacted,
    logSizeBytes = logSizeBytes,
    maxLogSizeBytes = 15L * 1024 * 1024,
    canShareReport = canShareReport,
  )

  @Test
  fun `the help links send their events`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics()))

    onNodeWithText("Ask the community").performClick()
    onNodeWithText("Report a problem").performClick()

    assertThat(events).containsExactly(HelpSettingEvent.AskCommunityClick, HelpSettingEvent.ReportIssueClick)
  }

  @Test
  fun `where diagnostics are not supported only the links are shown`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = null))

    onNodeWithText("Report a problem").assertIsDisplayed()
    onNodeWithText("Opens a GitHub issue with your app, device and server versions filled in").assertIsDisplayed()
    onNodeWithText("Diagnostic logs").assertDoesNotExist()
    onNodeWithText("Collect diagnostic logs").assertDoesNotExist()
    onNodeWithText("Export report").assertDoesNotExist()
  }

  @Test
  fun `logs are off until the switch turns them on`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics(logsEnabled = false)))

    onNodeWithText("Collect diagnostic logs").performScrollTo().performClick()

    assertThat(events).containsExactly(HelpSettingEvent.DiagnosticLogsEnabled(true))
  }

  @Test
  fun `the switch turns collection back off`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics(logsEnabled = true)))

    onNodeWithText("Collect diagnostic logs").performScrollTo().performClick()

    assertThat(events).containsExactly(HelpSettingEvent.DiagnosticLogsEnabled(false))
  }

  @Test
  fun `a debug build's switch is locked on and warns that its logs are not redacted`() = runComposeUiTest {
    setHelpPane(
      HelpSettingsInfo(diagnostics = diagnostics(logsEnabled = true, logsAlwaysOn = true, logsRedacted = false)),
    )

    onNodeWithText("Always on in debug builds").performScrollTo().assertIsDisplayed()
    onNodeWithText("Collect diagnostic logs").performClick()
    onNodeWithText("Don't share a report from it publicly", substring = true).performScrollTo().assertIsDisplayed()

    assertThat(events).isEmpty()
  }

  @Test
  fun `exporting a report sends its event`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics()))

    onNodeWithText("Export report").performScrollTo().performClick()

    assertThat(events).containsExactly(HelpSettingEvent.ExportReportClick)
  }

  @Test
  fun `export says it shares the report only where there is a share sheet`() = runComposeUiTest {
    val saves = "Save a zip of the logs and your app and device details, to attach to a bug report"
    val shares = "Save a zip of the logs and your app and device details to Downloads, and share it from there"
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics(canShareReport = false)))

    onNodeWithText(saves).performScrollTo().assertIsDisplayed()
    onNodeWithText(shares).assertDoesNotExist()

    helpSettings = helpSettings.copy(diagnostics = diagnostics(canShareReport = true))
    waitForIdle()

    onNodeWithText(shares).performScrollTo().assertIsDisplayed()
    onNodeWithText(saves).assertDoesNotExist()
  }

  @Test
  fun `with nothing collected there is nothing to delete`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics(logSizeBytes = 0L)))

    onNodeWithText("Nothing collected yet").performScrollTo().assertIsDisplayed()
    onNodeWithText("Delete logs").assertIsNotEnabled()
  }

  @Test
  fun `deleting the logs asks first`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics(logsEnabled = true, logSizeBytes = 3L * 1024 * 1024)))

    onNodeWithText("3.0 MB on this device, of up to 15.0 MB kept").performScrollTo().assertIsDisplayed()
    onNodeWithText("Delete logs").performClick()
    onNodeWithText("Delete the logs?").assertIsDisplayed()
    assertThat(events).isEmpty()

    onNodeWithText("Cancel").performClick()
    onNodeWithText("Delete the logs?").assertDoesNotExist()
    assertThat(events).isEmpty()

    onNodeWithText("Delete logs").performClick()
    onNodeWithText("Delete").performClick()
    onNodeWithText("Delete the logs?").assertDoesNotExist()
    assertThat(events).containsExactly(HelpSettingEvent.DeleteLogsClick)
  }

  @Test
  fun `reporting a problem says it saves a report once there are logs`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics(logSizeBytes = 1024L)))

    onNodeWithText(
      "Opens a GitHub issue with your versions filled in, and saves a diagnostic report to attach to it",
    ).assertIsDisplayed()
  }

  @Test
  fun `while a report is collected nothing else can start`() = runComposeUiTest {
    setHelpPane(
      HelpSettingsInfo(
        diagnostics = diagnostics(logsEnabled = true, logSizeBytes = 1024L),
        working = HelpAction.ExportReport,
      ),
    )

    onNodeWithText("Collecting the report…").performScrollTo().assertIsDisplayed()
    onNodeWithText("Export report").assertIsNotEnabled()
    onNodeWithText("Report a problem").assertIsNotEnabled()
    onNodeWithText("Delete logs").assertIsNotEnabled()
  }

  @Test
  fun `a saved report is confirmed once`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics()))

    helpSettings = helpSettings.copy(notice = ReportNotice.Saved("campfire-report-20261228-143210.zip"))
    waitForIdle()

    assertThat(toasts).containsExactly("Report saved to Downloads")
    assertThat(events).containsExactly(HelpSettingEvent.NoticeShown)
  }

  @Test
  fun `a report saved outside Downloads names the folder`() = runComposeUiTest {
    setHelpPane(
      HelpSettingsInfo(
        diagnostics = diagnostics(),
        notice = ReportNotice.Saved("campfire-report-20261228-143210.zip", directory = "/home/listener"),
      ),
    )
    waitForIdle()

    assertThat(toasts).containsExactly("Report saved to /home/listener")
  }

  @Test
  fun `a failed report says so`() = runComposeUiTest {
    setHelpPane(HelpSettingsInfo(diagnostics = diagnostics(), notice = ReportNotice.Failed))
    waitForIdle()

    assertThat(toasts).containsExactly("Couldn't save the report")
    assertThat(events).containsExactly(HelpSettingEvent.NoticeShown)
  }

  private fun ComposeUiTest.setHelpPane(initial: HelpSettingsInfo) {
    helpSettings = initial
    setContent {
      CampfireTheme {
        CompositionLocalProvider(
          LocalWindowSizeClass provides WindowSizeClass(minWidthDp = 400, minHeightDp = 800),
          LocalContentLayout provides ContentLayout.Root,
          LocalToast provides Toast { message, _ ->
            toasts += message
            ToastHandle {}
          },
        ) {
          HelpPane(
            helpSettings = helpSettings,
            eventSink = { events += it },
            onBackClick = {},
          )
        }
      }
    }
  }
}
