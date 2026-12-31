// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.settings.panes

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.campfire.core.Platform
import app.campfire.core.currentPlatform
import app.campfire.ui.settings.SettingsUiEvent.DeveloperSettingEvent
import app.campfire.ui.settings.SettingsUiState
import app.campfire.ui.settings.composables.ActionSetting
import app.campfire.ui.settings.composables.DurationInputSetting
import app.campfire.ui.settings.composables.Header
import app.campfire.ui.settings.composables.SwitchSetting
import campfire.features.settings.ui.generated.resources.Res
import campfire.features.settings.ui.generated.resources.developer_settings_session_age_subtitle
import campfire.features.settings.ui.generated.resources.developer_settings_session_age_title
import campfire.features.settings.ui.generated.resources.developer_settings_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeveloperPane(
  state: SettingsUiState,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SettingPaneLayout(
    title = { Text(stringResource(Res.string.developer_settings_title)) },
    onBackClick = onBackClick,
    modifier = modifier,
  ) {
    Header(
      title = { Text("Account") },
    )

    ActionSetting(
      headlineContent = { Text("Invalidate current account") },
      supportingContent = {
        Text("Simulate an expired auth token on the current account for testing re-authentication.")
      },
      onClick = {
        state.eventSink(DeveloperSettingEvent.InvalidateCurrentAccount)
      },
    )

    Header(
      title = { Text("Misc") },
    )

    DurationInputSetting(
      value = state.developerSettings.sessionAge,
      onValueChange = { state.eventSink(DeveloperSettingEvent.SessionAge(it)) },
      headlineContent = { Text(stringResource(Res.string.developer_settings_session_age_title)) },
      supportingContent = { Text(stringResource(Res.string.developer_settings_session_age_subtitle)) },
    )

    if (currentPlatform == Platform.ANDROID) {
      DurationInputSetting(
        value = state.developerSettings.hlsLargeItemThreshold,
        onValueChange = { state.eventSink(DeveloperSettingEvent.HlsLargeItemThreshold(it)) },
        headlineContent = { Text("HLS large-item threshold") },
        supportingContent = {
          Text(
            "Single-file books longer than this stream over HLS when the streaming method " +
              "is set to Auto.",
          )
        },
      )

      SwitchSetting(
        value = !state.developerSettings.showWidgetPinningPrompt,
        onValueChange = {
          state.eventSink(DeveloperSettingEvent.ShowWidgetPinningChange(!it))
        },
        headlineContent = { Text("Show widget pinning dialog") },
        supportingContent = {
          Text("Next time content is played, the user will be prompted to pin the playback widget")
        },
      )

      Header(
        title = { Text("Playback") },
      )

      ActionSetting(
        headlineContent = { Text("Audio output") },
        supportingContent = {
          val audioOutput = state.developerSettings.audioOutput
          Text(
            buildString {
              append(audioOutput.verdict())
              audioOutput?.takeIf { it.offloaded != null || it.format != null }?.let {
                append("\n")
                append(it.details())
              }
            },
          )
        },
      )

      if (state.applicationInfo.debugBuild) {
        SwitchSetting(
          value = state.developerSettings.offloadSlowSpeeds,
          onValueChange = {
            state.eventSink(DeveloperSettingEvent.OffloadSlowSpeeds(it))
          },
          headlineContent = { Text("Low-power playback below 1x") },
          supportingContent = {
            Text(
              "Normally off below 1x because playback can get stuck (androidx/media#3656). Turn on " +
                "to test a Media3 fix.",
            )
          },
        )
      }

      Header(
        title = { Text("Network") },
      )

      SwitchSetting(
        value = state.developerSettings.adaptToUnreachableServer,
        onValueChange = {
          state.eventSink(DeveloperSettingEvent.AdaptToUnreachableServer(it))
        },
        headlineContent = { Text("Adapt to unreachable server") },
        supportingContent = {
          Text(
            "While the server can't be reached, fail requests fast and retry at growing intervals " +
              "(30s up to 10m), and slow socket reconnects. Turn off for plain network behavior.",
          )
        },
      )

      val diagnostics = state.developerSettings.networkDiagnostics
      ActionSetting(
        headlineContent = { Text("Reachability") },
        supportingContent = {
          Text(
            buildString {
              append("Status: ${diagnostics.reachability}")
              append("\nIn range: ${diagnostics.inRange}")
              append("\nLocal server: ${diagnostics.isLocalServer}")
              append("\nLocal network permission missing: ${diagnostics.localNetworkPermissionMissing}")
            },
          )
        },
      )

      ActionSetting(
        headlineContent = { Text("Current network") },
        supportingContent = {
          val network = diagnostics.network
          Text(
            if (!diagnostics.networkSupported) {
              "Not available on this platform"
            } else {
              buildString {
                append("Connected: ${network.connected}, metered: ${network.metered}")
                append("\nTransports: ${network.transports.joinToString().ifEmpty { "none" }}")
                append("\nSubnet: ${network.fingerprint?.subnet ?: "none"}")
                append("\nGateway: ${network.fingerprint?.gateway ?: "none"}")
                append("\nDomain: ${network.domain ?: "none"}")
              }
            },
          )
        },
      )

      Header(
        title = { Text("Media Buttons") },
      )

      val packages = state.developerSettings.mediaButtonPackages
      ActionSetting(
        headlineContent = { Text("Observed media button packages") },
        supportingContent = {
          Text(
            text = if (packages.isEmpty()) {
              "No skip-next / skip-previous events have been received yet. Trigger your Bluetooth " +
                "or remote control to see which package sends the events."
            } else {
              packages.sorted().joinToString(separator = "\n")
            },
          )
        },
      )

      ActionSetting(
        headlineContent = { Text("Clear observed media button packages") },
        supportingContent = { Text("Reset the list above.") },
        onClick = {
          state.eventSink(DeveloperSettingEvent.ClearMediaButtonPackages)
        },
      )
    }

    if (state.applicationInfo.debugBuild) {
      Header(
        title = { Text("App Updates") },
      )

      SwitchSetting(
        value = state.developerSettings.fakeAppUpdateAvailable,
        onValueChange = {
          state.eventSink(DeveloperSettingEvent.FakeAppUpdateAvailable(it))
        },
        headlineContent = { Text("Update available") },
        supportingContent = {
          Text("Fake an available app update to test the drawer widget and update details sheet.")
        },
      )

      SwitchSetting(
        value = state.developerSettings.fakeAppUpdateFailDownload,
        onValueChange = {
          state.eventSink(DeveloperSettingEvent.FakeAppUpdateFailDownload(it))
        },
        headlineContent = { Text("Fail update downloads") },
        supportingContent = {
          Text("Simulated update downloads will fail partway through to test the retry UX.")
        },
      )

      ActionSetting(
        headlineContent = { Text("Reset dismissed widget") },
        supportingContent = {
          Text("Clears dismissals of the update widget so it shows in the drawer again.")
        },
        onClick = {
          state.eventSink(DeveloperSettingEvent.ResetAppUpdateDismissals)
        },
      )
    }

    Header(
      title = { Text("Analytics") },
    )

    ActionSetting(
      headlineContent = { Text("Analytics Debug State") },
      supportingContent = { Text(state.developerSettings.analyticsDebugState) },
    )
  }
}
