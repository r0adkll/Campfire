// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.ui.playback.expanded.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.glass.rememberGlassSurface
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.LocalPlatformSymbols
import app.campfire.common.compose.icons.PlatformIcon
import app.campfire.common.compose.icons.rounded.Bookmarks
import app.campfire.common.compose.icons.rounded.Description
import app.campfire.common.compose.icons.rounded.Equalizer
import app.campfire.common.compose.icons.rounded.History
import app.campfire.common.compose.icons.rounded.List
import app.campfire.common.compose.widgets.IconButtonTooltip
import app.campfire.core.extensions.fluentIf
import campfire.features.sessions.ui.generated.resources.Res
import campfire.features.sessions.ui.generated.resources.action_bookmarks
import campfire.features.sessions.ui.generated.resources.action_chapters
import campfire.features.sessions.ui.generated.resources.action_description
import campfire.features.sessions.ui.generated.resources.action_equalizer
import campfire.features.sessions.ui.generated.resources.action_history
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ActionRow(
  onBookmarksClick: () -> Unit,
  speedContent: @Composable () -> Unit,
  timerContent: @Composable () -> Unit,
  /** The app-volume control, or null to leave no slot for it — mobile has no app volume. */
  volumeContent: (@Composable () -> Unit)? = null,
  /** The output-device picker, or null to leave no slot for it. */
  outputDeviceContent: (@Composable () -> Unit)? = null,
  onEqualizerClick: () -> Unit,
  showEqualizer: Boolean,
  onChapterListClick: () -> Unit,
  showChapters: Boolean,
  onDescriptionClick: () -> Unit,
  showDescription: Boolean,
  onHistoryClick: () -> Unit,
  showHistory: Boolean,
  modifier: Modifier = Modifier,
) {
  val glassShape = RoundedCornerShape(50)
  val glass = if (LocalPlatformSymbols.current != null) {
    rememberGlassSurface(glassShape, MaterialTheme.colorScheme.surfaceContainerHigh)
      ?: Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, glassShape)
  } else {
    null
  }
  Row(
    modifier = modifier
      .fillMaxWidth()
      .fluentIf(glass != null) {
        padding(horizontal = 24.dp, vertical = 8.dp)
          .then(glass!!)
      }
      .padding(horizontal = if (glass != null) 4.dp else 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceEvenly,
  ) {
    ActionContent(
      onBookmarksClick = onBookmarksClick,
      speedContent = speedContent,
      timerContent = timerContent,
      volumeContent = volumeContent,
      outputDeviceContent = outputDeviceContent,
      onEqualizerClick = onEqualizerClick,
      showEqualizer = showEqualizer,
      onChapterListClick = onChapterListClick,
      showChapters = showChapters,
      onDescriptionClick = onDescriptionClick,
      showDescription = showDescription,
      onHistoryClick = onHistoryClick,
      showHistory = showHistory,
      actionModifier = Modifier.weight(1f),
    )
  }
}

@Composable
internal fun ActionColumn(
  onBookmarksClick: () -> Unit,
  speedContent: @Composable () -> Unit,
  timerContent: @Composable () -> Unit,
  /** The app-volume control, or null to leave no slot for it — mobile has no app volume. */
  volumeContent: (@Composable () -> Unit)? = null,
  /** The output-device picker, or null to leave no slot for it. */
  outputDeviceContent: (@Composable () -> Unit)? = null,
  onEqualizerClick: () -> Unit,
  showEqualizer: Boolean,
  onChapterListClick: () -> Unit,
  showChapters: Boolean,
  onDescriptionClick: () -> Unit,
  showDescription: Boolean,
  onHistoryClick: () -> Unit,
  showHistory: Boolean,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxHeight()
      .width(72.dp),
    verticalArrangement = Arrangement.SpaceEvenly,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    ActionContent(
      onBookmarksClick = onBookmarksClick,
      speedContent = speedContent,
      timerContent = timerContent,
      volumeContent = volumeContent,
      outputDeviceContent = outputDeviceContent,
      onEqualizerClick = onEqualizerClick,
      showEqualizer = showEqualizer,
      onChapterListClick = onChapterListClick,
      showChapters = showChapters,
      onDescriptionClick = onDescriptionClick,
      showDescription = showDescription,
      onHistoryClick = onHistoryClick,
      showHistory = showHistory,
      actionModifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun ActionContent(
  onBookmarksClick: () -> Unit,
  speedContent: @Composable () -> Unit,
  timerContent: @Composable () -> Unit,
  /** The app-volume control, or null to leave no slot for it — mobile has no app volume. */
  volumeContent: (@Composable () -> Unit)? = null,
  /** The output-device picker, or null to leave no slot for it. */
  outputDeviceContent: (@Composable () -> Unit)? = null,
  onEqualizerClick: () -> Unit,
  showEqualizer: Boolean,
  onChapterListClick: () -> Unit,
  showChapters: Boolean,
  onDescriptionClick: () -> Unit,
  showDescription: Boolean,
  onHistoryClick: () -> Unit,
  showHistory: Boolean,
  actionModifier: Modifier = Modifier,
) {
  Box(
    modifier = actionModifier,
    contentAlignment = Alignment.Center,
  ) {
    val bookmarksLabel = stringResource(Res.string.action_bookmarks)
    IconButtonTooltip(text = bookmarksLabel) {
      IconButton(
        onClick = onBookmarksClick,
      ) {
        PlatformIcon(CampfireIcons.Rounded.Bookmarks, contentDescription = bookmarksLabel)
      }
    }
  }

  Box(
    modifier = actionModifier,
    contentAlignment = Alignment.Center,
  ) {
    speedContent()
  }

  Box(
    modifier = actionModifier,
    contentAlignment = Alignment.Center,
  ) {
    timerContent()
  }

  if (showEqualizer) {
    Box(
      modifier = actionModifier,
      contentAlignment = Alignment.Center,
    ) {
      val equalizerLabel = stringResource(Res.string.action_equalizer)
      IconButtonTooltip(text = equalizerLabel) {
        IconButton(
          onClick = onEqualizerClick,
        ) {
          Icon(CampfireIcons.Rounded.Equalizer, contentDescription = equalizerLabel)
        }
      }
    }
  }

  if (showChapters) {
    Box(
      modifier = actionModifier,
      contentAlignment = Alignment.Center,
    ) {
      val chaptersLabel = stringResource(Res.string.action_chapters)
      IconButtonTooltip(text = chaptersLabel) {
        IconButton(
          onClick = onChapterListClick,
        ) {
          PlatformIcon(CampfireIcons.Rounded.List, contentDescription = chaptersLabel)
        }
      }
    }
  }

  if (showDescription) {
    Box(
      modifier = actionModifier,
      contentAlignment = Alignment.Center,
    ) {
      val descriptionLabel = stringResource(Res.string.action_description)
      IconButtonTooltip(text = descriptionLabel) {
        IconButton(
          onClick = onDescriptionClick,
        ) {
          PlatformIcon(CampfireIcons.Rounded.Description, contentDescription = descriptionLabel)
        }
      }
    }
  }

  if (showHistory) {
    Box(
      modifier = actionModifier,
      contentAlignment = Alignment.Center,
    ) {
      val historyLabel = stringResource(Res.string.action_history)
      IconButtonTooltip(text = historyLabel) {
        IconButton(
          onClick = onHistoryClick,
        ) {
          PlatformIcon(CampfireIcons.Rounded.History, contentDescription = historyLabel)
        }
      }
    }
  }

  // Each slot shares the row equally, so an empty one would still take its share and shove the
  // rest off centre; absent controls get no slot at all.
  if (volumeContent != null) {
    Box(
      modifier = actionModifier,
      contentAlignment = Alignment.Center,
    ) {
      volumeContent()
    }
  }

  if (outputDeviceContent != null) {
    Box(
      modifier = actionModifier,
      contentAlignment = Alignment.Center,
    ) {
      outputDeviceContent()
    }
  }
}
