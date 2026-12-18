// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.libraries.ui.detail.composables

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.LibraryAdd
import app.campfire.common.compose.icons.rounded.MoreVert
import app.campfire.common.compose.icons.rounded.Palette
import app.campfire.common.compose.icons.rounded.Sync
import app.campfire.common.compose.widgets.pagebar.PageAction
import app.campfire.common.compose.widgets.pagebar.PageMenuItem
import app.campfire.common.compose.widgets.pagebar.SystemPageActions
import app.campfire.common.compose.widgets.pagebar.SystemPageBarState
import app.campfire.libraries.ui.detail.manage.ItemAction
import app.campfire.libraries.ui.detail.manage.icon
import app.campfire.libraries.ui.detail.manage.label
import campfire.features.libraries.ui.generated.resources.Res
import campfire.features.libraries.ui.generated.resources.action_theme_swatch
import campfire.features.libraries.ui.generated.resources.cd_add_to_collection
import campfire.features.libraries.ui.generated.resources.cd_cover_color
import campfire.features.libraries.ui.generated.resources.cd_more_actions
import com.r0adkll.swatchbuckler.compose.Swatch
import org.jetbrains.compose.resources.stringResource

/** The item page's actions, in the platform's own bar. */
@Composable
internal fun LibraryItemPageActions(
  pageBar: SystemPageBarState,
  swatch: Swatch?,
  itemActions: List<ItemAction>,
  onColorClick: (Color) -> Unit,
  onAddToCollectionClick: (() -> Unit)?,
  onItemAction: (ItemAction) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = swatch?.let { listOf(it.dominant) + it.vibrant }.orEmpty()
  val colorItems = colors.mapIndexed { index, color ->
    PageMenuItem(
      label = stringResource(Res.string.cd_cover_color, index + 1),
      color = color,
      onClick = { onColorClick(color) },
    )
  }
  val actionItems = itemActions.map { action ->
    PageMenuItem(
      label = stringResource(action.label),
      // Scanning shares its icon with refreshing, which has a symbol of its own
      icon = if (action == ItemAction.Rescan) CampfireIcons.Rounded.Sync else action.icon,
      isDestructive = action == ItemAction.Delete,
      onClick = { onItemAction(action) },
    )
  }
  val themeLabel = stringResource(Res.string.action_theme_swatch)
  val addToCollectionLabel = stringResource(Res.string.cd_add_to_collection)
  val moreActionsLabel = stringResource(Res.string.cd_more_actions)

  SystemPageActions(
    pageBar = pageBar,
    actions = buildList {
      if (colorItems.isNotEmpty()) {
        add(PageAction(CampfireIcons.Rounded.Palette, themeLabel, menu = colorItems))
      }
      if (onAddToCollectionClick != null) {
        add(PageAction(CampfireIcons.Rounded.LibraryAdd, addToCollectionLabel, onClick = onAddToCollectionClick))
      }
      if (actionItems.isNotEmpty()) {
        add(PageAction(CampfireIcons.Rounded.MoreVert, moreActionsLabel, menu = actionItems))
      }
    },
    modifier = modifier,
  )
}
