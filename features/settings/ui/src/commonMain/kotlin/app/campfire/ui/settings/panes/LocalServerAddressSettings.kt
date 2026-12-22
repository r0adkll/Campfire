// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.settings.panes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.Add
import app.campfire.common.compose.icons.rounded.Delete
import app.campfire.common.compose.icons.rounded.WifiHome
import app.campfire.common.compose.widgets.IconButtonTooltip
import app.campfire.ui.settings.LocalAddressError
import app.campfire.ui.settings.SettingsUiEvent.ConnectionSettingEvent
import app.campfire.ui.settings.composables.ActionSetting
import app.campfire.ui.settings.composables.Header
import app.campfire.ui.settings.composables.SettingListItem
import app.campfire.ui.settings.normalizeLocalServerUrl
import app.campfire.ui.settings.validateLocalServerUrl
import campfire.features.settings.ui.generated.resources.Res
import campfire.features.settings.ui.generated.resources.dialog_confirm_action
import campfire.features.settings.ui.generated.resources.dialog_dismiss_action
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_add
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_description
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_dialog_text
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_dialog_title
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_error_invalid
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_error_same
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_header
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_label
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_remove
import campfire.features.settings.ui.generated.resources.setting_connection_local_address_set_subtitle
import org.jetbrains.compose.resources.stringResource

/**
 * A second address for the server that's used while it answers on the current network, so listening
 * at home doesn't go out through a reverse proxy on the internet and back in.
 */
@Composable
internal fun LocalServerAddressSettings(
  localServerUrl: String?,
  serverUrl: String?,
  onEvent: (ConnectionSettingEvent) -> Unit,
  modifier: Modifier = Modifier,
) {
  var editing by remember { mutableStateOf(false) }

  Column(modifier) {
    Header(
      title = { Text(stringResource(Res.string.setting_connection_local_address_header)) },
    )

    SettingListItem(
      headlineContent = { Text(stringResource(Res.string.setting_connection_local_address_description)) },
    )

    if (localServerUrl == null) {
      ActionSetting(
        headlineContent = { Text(stringResource(Res.string.setting_connection_local_address_add)) },
        leadingContent = { Icon(CampfireIcons.Rounded.Add, contentDescription = null) },
        onClick = { editing = true },
      )
    } else {
      SettingListItem(
        headlineContent = { Text(localServerUrl) },
        supportingContent = { Text(stringResource(Res.string.setting_connection_local_address_set_subtitle)) },
        leadingContent = { Icon(CampfireIcons.Rounded.WifiHome, contentDescription = null) },
        trailingContent = {
          val removeLabel = stringResource(Res.string.setting_connection_local_address_remove)
          IconButtonTooltip(text = removeLabel) {
            IconButton(onClick = { onEvent(ConnectionSettingEvent.SaveLocalServerUrl(null)) }) {
              Icon(CampfireIcons.Rounded.Delete, contentDescription = removeLabel)
            }
          }
        },
        modifier = Modifier.clickable { editing = true },
      )
    }
  }

  if (editing) {
    LocalAddressDialog(
      originalValue = localServerUrl.orEmpty(),
      serverUrl = serverUrl,
      onSave = { url ->
        onEvent(ConnectionSettingEvent.SaveLocalServerUrl(url))
        editing = false
      },
      onDismiss = { editing = false },
    )
  }
}

@Composable
private fun LocalAddressDialog(
  originalValue: String,
  serverUrl: String?,
  onSave: (String?) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var value by remember { mutableStateOf(originalValue) }
  var showError by remember { mutableStateOf(false) }
  val error = validateLocalServerUrl(value, serverUrl)

  val save = {
    if (error == null) onSave(normalizeLocalServerUrl(value)) else showError = true
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = { Icon(CampfireIcons.Rounded.WifiHome, contentDescription = null) },
    title = { Text(stringResource(Res.string.setting_connection_local_address_dialog_title)) },
    text = {
      Column {
        Text(stringResource(Res.string.setting_connection_local_address_dialog_text))
        TextField(
          value = value,
          onValueChange = {
            value = it
            showError = false
          },
          label = { Text(stringResource(Res.string.setting_connection_local_address_label)) },
          placeholder = { Text(PLACEHOLDER) },
          singleLine = true,
          isError = showError && error != null,
          supportingText = if (showError && error != null) {
            { Text(error.message()) }
          } else {
            null
          },
          // The keyboard can cover the dialog buttons (e.g. in landscape), so Done saves too
          keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Uri,
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
          ),
          keyboardActions = KeyboardActions(onDone = { save() }),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = save) {
        Text(stringResource(Res.string.dialog_confirm_action))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(Res.string.dialog_dismiss_action))
      }
    },
    modifier = modifier,
  )
}

@Composable
private fun LocalAddressError.message(): String = stringResource(
  when (this) {
    LocalAddressError.Invalid -> Res.string.setting_connection_local_address_error_invalid
    LocalAddressError.SameAsServer -> Res.string.setting_connection_local_address_error_same
  },
)

private const val PLACEHOLDER = "http://192.168.1.10:13378"
