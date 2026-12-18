// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.collections.ui.detail.composables

import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.PlatformIcon
import app.campfire.common.compose.icons.rounded.Delete
import app.campfire.common.compose.widgets.CampfireTopAppBar
import app.campfire.common.compose.widgets.IconButtonTooltip
import app.campfire.common.compose.widgets.NavigationBackButton
import app.campfire.common.compose.widgets.pagebar.PageAction
import app.campfire.common.compose.widgets.pagebar.SystemPageActions
import app.campfire.common.compose.widgets.pagebar.currentSystemPageBar
import campfire.features.collections.ui.generated.resources.Res
import campfire.features.collections.ui.generated.resources.action_delete_collection
import org.jetbrains.compose.resources.stringResource

@Composable
fun CollectionDetailTopAppBar(
  name: String,
  canEdit: Boolean,
  scrollBehavior: TopAppBarScrollBehavior,
  onBack: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  CampfireTopAppBar(
    modifier = modifier,
    title = { Text(name) },
    scrollBehavior = scrollBehavior,
    navigationIcon = {
      NavigationBackButton(onClick = onBack)
    },
    actions = actions@{
      if (canEdit) {
        val deleteLabel = stringResource(Res.string.action_delete_collection)
        val pageBar = currentSystemPageBar()
        if (pageBar != null) {
          SystemPageActions(
            pageBar = pageBar,
            actions = listOf(PageAction(CampfireIcons.Rounded.Delete, deleteLabel, onClick = onDelete)),
          )
          return@actions
        }
        IconButtonTooltip(text = deleteLabel) {
          IconButton(
            onClick = onDelete,
          ) {
            PlatformIcon(
              CampfireIcons.Rounded.Delete,
              contentDescription = deleteLabel,
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    },
  )
}
