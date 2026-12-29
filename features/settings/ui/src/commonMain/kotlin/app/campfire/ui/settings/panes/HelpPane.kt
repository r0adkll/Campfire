// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.settings.panes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.BugReport
import app.campfire.common.compose.icons.rounded.Delete
import app.campfire.common.compose.icons.rounded.FolderZip
import app.campfire.common.compose.icons.rounded.Forum
import app.campfire.common.compose.icons.rounded.LogFile
import app.campfire.common.compose.toast.LocalToast
import app.campfire.core.extensions.asReadableBytes
import app.campfire.core.toast.Toast
import app.campfire.ui.settings.DiagnosticsInfo
import app.campfire.ui.settings.HelpAction
import app.campfire.ui.settings.HelpSettingsInfo
import app.campfire.ui.settings.ReportNotice
import app.campfire.ui.settings.SettingsUiEvent
import app.campfire.ui.settings.SettingsUiEvent.HelpSettingEvent
import app.campfire.ui.settings.SettingsUiState
import app.campfire.ui.settings.composables.ActionSetting
import app.campfire.ui.settings.composables.Header
import app.campfire.ui.settings.composables.HorizontalSettingPadding
import app.campfire.ui.settings.composables.SwitchSetting
import campfire.features.settings.ui.generated.resources.Res
import campfire.features.settings.ui.generated.resources.help_ask_community_subtitle
import campfire.features.settings.ui.generated.resources.help_ask_community_title
import campfire.features.settings.ui.generated.resources.help_delete_logs_cancel_action
import campfire.features.settings.ui.generated.resources.help_delete_logs_confirm_action
import campfire.features.settings.ui.generated.resources.help_delete_logs_confirm_text
import campfire.features.settings.ui.generated.resources.help_delete_logs_confirm_title
import campfire.features.settings.ui.generated.resources.help_delete_logs_empty_subtitle
import campfire.features.settings.ui.generated.resources.help_delete_logs_subtitle
import campfire.features.settings.ui.generated.resources.help_delete_logs_title
import campfire.features.settings.ui.generated.resources.help_export_share_subtitle
import campfire.features.settings.ui.generated.resources.help_export_subtitle
import campfire.features.settings.ui.generated.resources.help_export_title
import campfire.features.settings.ui.generated.resources.help_export_working
import campfire.features.settings.ui.generated.resources.help_header_diagnostics
import campfire.features.settings.ui.generated.resources.help_header_support
import campfire.features.settings.ui.generated.resources.help_logs_always_on_subtitle
import campfire.features.settings.ui.generated.resources.help_logs_subtitle
import campfire.features.settings.ui.generated.resources.help_logs_title
import campfire.features.settings.ui.generated.resources.help_notice_failed
import campfire.features.settings.ui.generated.resources.help_notice_saved
import campfire.features.settings.ui.generated.resources.help_notice_saved_to
import campfire.features.settings.ui.generated.resources.help_privacy_note
import campfire.features.settings.ui.generated.resources.help_privacy_note_unredacted
import campfire.features.settings.ui.generated.resources.help_report_issue_subtitle
import campfire.features.settings.ui.generated.resources.help_report_issue_title
import campfire.features.settings.ui.generated.resources.help_report_issue_with_logs_subtitle
import campfire.features.settings.ui.generated.resources.setting_help_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HelpPane(
  state: SettingsUiState,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  HelpPane(
    helpSettings = state.helpSettings,
    eventSink = state.eventSink,
    onBackClick = onBackClick,
    modifier = modifier,
  )
}

/** The Help & feedback pane from just what it shows, so it can be tested without a whole [SettingsUiState]. */
@Composable
internal fun HelpPane(
  helpSettings: HelpSettingsInfo,
  eventSink: (SettingsUiEvent) -> Unit,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val diagnostics = helpSettings.diagnostics
  val hasLogs = diagnostics != null && diagnostics.logSizeBytes > 0L
  val idle = helpSettings.working == null

  ReportNoticeToast(
    notice = helpSettings.notice,
    onShown = { eventSink(HelpSettingEvent.NoticeShown) },
  )

  SettingPaneLayout(
    title = { Text(stringResource(Res.string.setting_help_title)) },
    onBackClick = onBackClick,
    modifier = modifier,
  ) {
    Header(
      title = { Text(stringResource(Res.string.help_header_support)) },
    )

    ActionSetting(
      leadingContent = { Icon(CampfireIcons.Rounded.Forum, contentDescription = null) },
      headlineContent = { Text(stringResource(Res.string.help_ask_community_title)) },
      supportingContent = { Text(stringResource(Res.string.help_ask_community_subtitle)) },
      onClick = { eventSink(HelpSettingEvent.AskCommunityClick) },
    )

    ActionSetting(
      leadingContent = { Icon(CampfireIcons.Rounded.BugReport, contentDescription = null) },
      headlineContent = { Text(stringResource(Res.string.help_report_issue_title)) },
      supportingContent = {
        Text(
          stringResource(
            when {
              helpSettings.working == HelpAction.ReportIssue -> Res.string.help_export_working
              // The report is only worth attaching once there are logs in it.
              hasLogs -> Res.string.help_report_issue_with_logs_subtitle
              else -> Res.string.help_report_issue_subtitle
            },
          ),
        )
      },
      trailingContent = workingIndicator(helpSettings.working == HelpAction.ReportIssue),
      onClick = { eventSink(HelpSettingEvent.ReportIssueClick) }.takeIf { idle },
      modifier = Modifier.dimmedUnless(idle || helpSettings.working == HelpAction.ReportIssue),
    )

    if (diagnostics != null) {
      DiagnosticsSection(
        diagnostics = diagnostics,
        working = helpSettings.working,
        eventSink = eventSink,
      )
    }
  }
}

@Composable
private fun DiagnosticsSection(
  diagnostics: DiagnosticsInfo,
  working: HelpAction?,
  eventSink: (SettingsUiEvent) -> Unit,
  modifier: Modifier = Modifier,
) = Column(
  modifier = modifier,
  // The pane's own spacing between rows.
  verticalArrangement = Arrangement.spacedBy(4.dp),
) {
  val idle = working == null
  val hasLogs = diagnostics.logSizeBytes > 0L

  Header(
    title = { Text(stringResource(Res.string.help_header_diagnostics)) },
  )

  SwitchSetting(
    value = diagnostics.logsEnabled,
    onValueChange = { enabled ->
      if (!diagnostics.logsAlwaysOn) eventSink(HelpSettingEvent.DiagnosticLogsEnabled(enabled))
    },
    headlineContent = { Text(stringResource(Res.string.help_logs_title)) },
    supportingContent = {
      Text(
        stringResource(
          if (diagnostics.logsAlwaysOn) Res.string.help_logs_always_on_subtitle else Res.string.help_logs_subtitle,
        ),
      )
    },
    leadingContent = { Icon(CampfireIcons.Rounded.LogFile, contentDescription = null) },
    modifier = Modifier.dimmedUnless(!diagnostics.logsAlwaysOn),
  )

  ActionSetting(
    leadingContent = { Icon(CampfireIcons.Rounded.FolderZip, contentDescription = null) },
    headlineContent = { Text(stringResource(Res.string.help_export_title)) },
    supportingContent = {
      Text(
        stringResource(
          when {
            working == HelpAction.ExportReport -> Res.string.help_export_working
            diagnostics.canShareReport -> Res.string.help_export_share_subtitle
            else -> Res.string.help_export_subtitle
          },
        ),
      )
    },
    trailingContent = workingIndicator(working == HelpAction.ExportReport),
    onClick = { eventSink(HelpSettingEvent.ExportReportClick) }.takeIf { idle },
    modifier = Modifier.dimmedUnless(idle || working == HelpAction.ExportReport),
  )

  var confirmDelete by rememberSaveable { mutableStateOf(false) }
  ActionSetting(
    leadingContent = { Icon(CampfireIcons.Rounded.Delete, contentDescription = null) },
    headlineContent = { Text(stringResource(Res.string.help_delete_logs_title)) },
    supportingContent = {
      Text(
        if (hasLogs) {
          stringResource(
            Res.string.help_delete_logs_subtitle,
            diagnostics.logSizeBytes.asReadableBytes(),
            diagnostics.maxLogSizeBytes.asReadableBytes(),
          )
        } else {
          stringResource(Res.string.help_delete_logs_empty_subtitle)
        },
      )
    },
    onClick = { confirmDelete = true }.takeIf { hasLogs && idle },
    modifier = Modifier.dimmedUnless(hasLogs && idle),
  )

  if (confirmDelete) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text(stringResource(Res.string.help_delete_logs_confirm_title)) },
      text = { Text(stringResource(Res.string.help_delete_logs_confirm_text)) },
      confirmButton = {
        TextButton(
          onClick = {
            confirmDelete = false
            eventSink(HelpSettingEvent.DeleteLogsClick)
          },
        ) {
          Text(stringResource(Res.string.help_delete_logs_confirm_action))
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDelete = false }) {
          Text(stringResource(Res.string.help_delete_logs_cancel_action))
        }
      },
    )
  }

  Text(
    text = stringResource(
      if (diagnostics.logsRedacted) Res.string.help_privacy_note else Res.string.help_privacy_note_unredacted,
    ),
    style = MaterialTheme.typography.bodySmall,
    color = if (diagnostics.logsRedacted) {
      MaterialTheme.colorScheme.onSurfaceVariant
    } else {
      MaterialTheme.colorScheme.error
    },
    modifier = Modifier.padding(horizontal = HorizontalSettingPadding, vertical = 12.dp),
  )
}

/**
 * Confirms what became of a report, once, as a toast. Kept to where it went: a toast is one
 * line, and the file name alone fills it.
 */
@Composable
private fun ReportNoticeToast(
  notice: ReportNotice?,
  onShown: () -> Unit,
) {
  val toast = LocalToast.current
  val message = when (notice) {
    null -> null
    is ReportNotice.Saved -> if (notice.directory == null) {
      stringResource(Res.string.help_notice_saved)
    } else {
      stringResource(Res.string.help_notice_saved_to, notice.directory)
    }
    ReportNotice.Failed -> stringResource(Res.string.help_notice_failed)
  }
  LaunchedEffect(notice, message) {
    if (message == null) return@LaunchedEffect
    toast.show(message, Toast.Duration.LONG)
    onShown()
  }
}

/** A small spinner for the row whose action is running, or nothing. */
private fun workingIndicator(working: Boolean): (@Composable () -> Unit)? = if (working) {
  { CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) }
} else {
  null
}

private fun Modifier.dimmedUnless(available: Boolean): Modifier = if (available) this else alpha(DISABLED_ALPHA)

private const val DISABLED_ALPHA = 0.38f
