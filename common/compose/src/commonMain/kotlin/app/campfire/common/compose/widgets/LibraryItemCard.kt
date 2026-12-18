// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

@file:OptIn(ExperimentalSharedTransitionApi::class)

package app.campfire.common.compose.widgets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.campfire.common.compose.extensions.thenIfNotNull
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.CheckCircle
import app.campfire.common.compose.icons.rounded.Circle
import app.campfire.common.compose.icons.rounded.CloudDone
import app.campfire.common.compose.icons.rounded.FatCheck
import app.campfire.common.compose.icons.rounded.Warning
import app.campfire.common.compose.theme.colorScheme
import app.campfire.common.compose.util.rememberThemeDispatcherListener
import app.campfire.core.model.LibraryItem
import app.campfire.core.model.MediaProgress
import app.campfire.core.model.PodcastEpisode
import app.campfire.core.offline.OfflineStatus
import campfire.common.compose.generated.resources.Res
import campfire.common.compose.generated.resources.cover_badge_episode
import campfire.common.compose.generated.resources.cover_badge_episode_number
import campfire.common.compose.generated.resources.item_actions_label
import campfire.common.compose.generated.resources.placeholder_book
import campfire.common.compose.generated.resources.unfinished_episodes
import campfire.common.compose.generated.resources.unfinished_episodes_capped
import campfire.common.compose.generated.resources.unknown_author_name
import campfire.common.compose.generated.resources.unknown_library_title
import com.slack.circuit.sharedelements.SharedElementTransitionScope
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val CardMaxWidth = 400.dp

data class LibraryItemSharedTransitionKey(
  val id: String,
  val type: ElementType,
) {
  enum class ElementType {
    Image,
    Bounds,
    Title,
  }
}

val LocalItemCardMarquee = compositionLocalOf { true }

/**
 * @param subtitle Replaces the author line under the title; null keeps the author.
 * @param unfinishedEpisodes How many of a podcast's episodes the user hasn't finished, badged on
 * the cover when above 0.
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryItemCard(
  item: LibraryItem,
  episode: PodcastEpisode? = null,
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  sharedTransitionKey: String = item.id,
  sharedTransitionZIndex: Float = 0f,
  isSelectable: Boolean = false,
  selected: Boolean = false,
  showInformation: Boolean = true,
  subtitle: String? = null,
  marqueeEnabled: Boolean = LocalItemCardMarquee.current,
  offlineStatus: OfflineStatus = OfflineStatus.None,
  unfinishedEpisodes: Int = 0,
  progress: MediaProgress? = item.userMediaProgress,
  shape: Shape = MaterialTheme.shapes.largeIncreased,
  colors: CardColors = CardDefaults.elevatedCardColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
  ),
) = SharedElementTransitionScope {
  val animationScope = findAnimatedScope(SharedElementTransitionScope.AnimatedScope.Navigation)

  // A card that handles its own taps offers the item's actions too. An episode's card leaves them
  // out, as they'd act on the whole podcast.
  val openActions = if (onClick != null && episode == null) rememberLibraryItemActionsOpener(item) else null

  val decorationSize = if (showInformation) CoverDecorationSize.Regular else CoverDecorationSize.Compact

  ElevatedContentCard(
    modifier = modifier
      .thenIfNotNull(animationScope) { scope ->
        sharedBounds(
          sharedContentState = rememberSharedContentState(
            LibraryItemSharedTransitionKey(
              id = sharedTransitionKey,
              type = LibraryItemSharedTransitionKey.ElementType.Bounds,
            ),
          ),
          animatedVisibilityScope = scope,
        )
      }
      .onRightClick(openActions?.let { open -> { pointer -> open(pointer) } }),
    onClick = onClick,
    colors = colors,
    shape = shape,
    onLongClick = openActions?.let { open -> { open(null) } },
    onLongClickLabel = stringResource(Res.string.item_actions_label),
  ) {
    Box {
      Column {
        LibraryItemCardImage(
          item = item,
          sharedTransitionKey = sharedTransitionKey,
          sharedTransitionZIndex = sharedTransitionZIndex,
          shape = shape,
          decorator = { isTransitioning ->
            // Render the progress decoration
            ProgressDecorator(
              progress = progress,
              isTransitioning = isTransitioning,
              size = decorationSize,
            )

            if (episode != null) {
              // Render the podcast episode decoration
              PodcastEpisodeDecorator(
                episode = episode,
                offlineStatus = offlineStatus,
                isTransitioning = isTransitioning,
                size = decorationSize,
              )
            } else if (item.isEbookOnly) {
              // Render the ebook format decoration
              EbookFormatDecorator(
                format = item.media.ebookFormat.orEmpty(),
                offlineStatus = offlineStatus,
                isTransitioning = isTransitioning,
                size = decorationSize,
              )
            } else if (unfinishedEpisodes > 0) {
              // Render the podcast's unfinished episode count
              UnfinishedEpisodesDecorator(
                count = unfinishedEpisodes,
                offlineStatus = offlineStatus,
                isTransitioning = isTransitioning,
                size = decorationSize,
              )
            } else {
              // Render the offline status decoration
              OfflineStatusDecorator(
                offlineStatus = offlineStatus,
                isTransitioning = isTransitioning,
                size = decorationSize,
              )
            }
          },
        )
        if (showInformation) {
          if (episode != null) {
            LibraryItemCardInformation(
              item = item,
              episode = episode,
              marqueeEnabled = marqueeEnabled,
              sharedTransitionKey = sharedTransitionKey,
            )
          } else {
            LibraryItemCardInformation(
              item = item,
              subtitle = subtitle,
              marqueeEnabled = marqueeEnabled,
              sharedTransitionKey = sharedTransitionKey,
            )
          }
        }
      }

      LibraryItemCardEditingScrim(
        isSelectable = isSelectable,
        selected = selected,
        modifier = Modifier.matchParentSize(),
        shape = shape,
      )
    }
  }
}

typealias LibraryItemDecorator = @Composable BoxScope.(isTransitioning: Boolean) -> Unit

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryItemCardImage(
  item: LibraryItem,
  sharedTransitionKey: String,
  sharedTransitionZIndex: Float,
  modifier: Modifier = Modifier,
  decorator: LibraryItemDecorator? = null,
  shape: Shape = MaterialTheme.shapes.largeIncreased,
) = SharedElementTransitionScope {
  val animationScope = findAnimatedScope(SharedElementTransitionScope.AnimatedScope.Navigation)

  Box(
    modifier = modifier.clip(shape),
  ) {
    CoverImage(
      imageUrl = item.media.coverImageUrl,
      contentDescription = item.media.metadata.title,
      placeholder = painterResource(Res.drawable.placeholder_book),
      // The rendition the card is drawn at. A fixed CoverImageSize (256dp) asked a ~160dp grid cell
      // for a larger bucket: up to 4x the pixels to download, decode and upload while scrolling
      requestSize = Dp.Unspecified,
      // Sized by the card, so a taller library cover fills it
      size = Dp.Unspecified,
      shape = shape,
      imageBitmapListener = rememberThemeDispatcherListener(item.id),
      modifier = Modifier
        .aspectRatio(coverAspectRatio(item.libraryId))
        .fillMaxWidth()
        .widthIn(max = CardMaxWidth)
        .clip(shape),
      sharedElementModifier = Modifier
        .fillMaxSize()
        .thenIfNotNull(animationScope) { scope ->
          sharedElement(
            sharedContentState = rememberSharedContentState(
              LibraryItemSharedTransitionKey(
                id = sharedTransitionKey,
                type = LibraryItemSharedTransitionKey.ElementType.Image,
              ),
            ),
            animatedVisibilityScope = scope,
            zIndexInOverlay = sharedTransitionZIndex,
          )
        },
    )

    val isTransitionVisible by remember {
      derivedStateOf {
        animationScope == null ||
          animationScope.transition.currentState == EnterExitState.Visible
      }
    }

    // Render decorators
    Box(
      modifier = Modifier
        .matchParentSize()
        .zIndex(1f),
    ) {
      decorator?.invoke(this, isTransitionVisible)
    }
  }
}

@Composable
private fun BoxScope.ProgressDecorator(
  progress: MediaProgress?,
  isTransitioning: Boolean,
  size: CoverDecorationSize,
) {
  progress?.let { mediaProgress ->
    if (mediaProgress.isFinished) {
      AnimatedVisibility(
        visible = isTransitioning,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
          .align(Alignment.TopStart),
      ) {
        MediaFinishedIndicator(
          size = size.badgeHeight,
          modifier = Modifier.padding(size.inset),
        )
      }
    } else {
      AnimatedVisibility(
        visible = isTransitioning,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
          .align(Alignment.BottomCenter),
      ) {
        MediaProgressBar(
          mediaProgress = mediaProgress,
          trackHeight = size.progressBarHeight,
          modifier = Modifier
            .fillMaxWidth(),
        )
      }
    }
  }
}

/**
 * The scale of the decorations over a card's cover: [Regular] over a card that shows its title,
 * [Compact] over the dense grid's bare covers. A badge is as tall as the finished check, and every
 * decoration sits [inset] in from the cover's corner.
 */
internal enum class CoverDecorationSize(
  val inset: Dp,
  val badgeHeight: Dp,
  val iconSize: Dp,
  val badgeHorizontalPadding: Dp,
  val progressBarHeight: Dp,
) {
  Regular(
    inset = 8.dp,
    badgeHeight = 24.dp,
    iconSize = 18.dp,
    badgeHorizontalPadding = 8.dp,
    progressBarHeight = LargeProgressBarHeight,
  ),
  Compact(
    inset = 4.dp,
    badgeHeight = 18.dp,
    iconSize = 14.dp,
    badgeHorizontalPadding = 6.dp,
    progressBarHeight = SmallProgressBarHeight,
  ),
}

@Composable
private fun BoxScope.TopEndDecoration(
  isTransitioning: Boolean,
  size: CoverDecorationSize,
  content: @Composable () -> Unit,
) {
  AnimatedVisibility(
    visible = isTransitioning,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = Modifier
      .align(Alignment.TopEnd)
      .padding(size.inset),
  ) {
    content()
  }
}

@Composable
private fun BoxScope.OfflineStatusDecorator(
  offlineStatus: OfflineStatus,
  isTransitioning: Boolean,
  size: CoverDecorationSize,
) {
  if (offlineStatus != OfflineStatus.None) {
    TopEndDecoration(isTransitioning, size) {
      // The same pill as the labelled badges, so it reads over light covers too
      CoverBadge(
        text = null,
        offlineStatus = offlineStatus,
        size = size,
      )
    }
  }
}

@Composable
private fun BoxScope.PodcastEpisodeDecorator(
  episode: PodcastEpisode,
  offlineStatus: OfflineStatus,
  isTransitioning: Boolean,
  size: CoverDecorationSize,
) {
  TopEndDecoration(isTransitioning, size) {
    // An episode without a number still says it's an episode, as its cover is the podcast's own
    val number = episode.episode?.takeIf { it.isNotBlank() }
    CoverBadge(
      text = if (number != null) {
        stringResource(Res.string.cover_badge_episode_number, number)
      } else {
        stringResource(Res.string.cover_badge_episode)
      },
      offlineStatus = offlineStatus,
      size = size,
    )
  }
}

@Composable
private fun BoxScope.EbookFormatDecorator(
  format: String,
  offlineStatus: OfflineStatus,
  isTransitioning: Boolean,
  size: CoverDecorationSize,
) {
  TopEndDecoration(isTransitioning, size) {
    CoverBadge(
      text = format.uppercase(),
      offlineStatus = offlineStatus,
      size = size,
    )
  }
}

/**
 * An ebook's [format], led by its [offlineStatus] once it's downloaded or on its way.
 */
@Composable
fun EbookFormatBadge(
  format: String,
  modifier: Modifier = Modifier,
  offlineStatus: OfflineStatus = OfflineStatus.None,
) {
  CoverBadge(
    text = format.uppercase(),
    offlineStatus = offlineStatus,
    size = CoverDecorationSize.Regular,
    modifier = modifier,
  )
}

@Composable
private fun BoxScope.UnfinishedEpisodesDecorator(
  count: Int,
  offlineStatus: OfflineStatus,
  isTransitioning: Boolean,
  size: CoverDecorationSize,
) {
  TopEndDecoration(isTransitioning, size) {
    UnfinishedEpisodesBadge(
      count = count,
      offlineStatus = offlineStatus,
      size = size,
    )
  }
}

/**
 * How many of a podcast's episodes the user hasn't finished, led by its [offlineStatus] once any
 * are downloaded or on their way. Counts over 99 show as 99+.
 */
@Composable
fun UnfinishedEpisodesBadge(
  count: Int,
  modifier: Modifier = Modifier,
  offlineStatus: OfflineStatus = OfflineStatus.None,
) {
  UnfinishedEpisodesBadge(count, offlineStatus, CoverDecorationSize.Regular, modifier)
}

@Composable
private fun UnfinishedEpisodesBadge(
  count: Int,
  offlineStatus: OfflineStatus,
  size: CoverDecorationSize,
  modifier: Modifier = Modifier,
) {
  // Read out in full, as the capped number on its own doesn't say what it counts
  val description = pluralStringResource(Res.plurals.unfinished_episodes, count, count)
  CoverBadge(
    text = if (count > MaxBadgedEpisodes) {
      stringResource(Res.string.unfinished_episodes_capped, MaxBadgedEpisodes)
    } else {
      count.toString()
    },
    offlineStatus = offlineStatus,
    size = size,
    modifier = modifier,
    textModifier = Modifier.semantics { contentDescription = description },
  )
}

/**
 * A label over a cover in a scrim pill, as tall as [size]'s finished check, led by
 * [offlineStatus] once the item is downloaded or on its way. A null [text] leaves the status on
 * its own in the pill.
 */
@Composable
private fun CoverBadge(
  text: String?,
  offlineStatus: OfflineStatus,
  size: CoverDecorationSize,
  modifier: Modifier = Modifier,
  textModifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .height(size.badgeHeight)
      .clip(CircleShape)
      .background(
        color = MaterialTheme.colorScheme.scrim.copy(CoverBadgeScrimAlpha),
      )
      .padding(horizontal = size.badgeHorizontalPadding),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (offlineStatus != OfflineStatus.None) {
      OfflineStatusIndicator(offlineStatus, size = size.iconSize, failedTint = coverBadgeErrorColor())
    }

    if (text != null) {
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        maxLines = 1,
        modifier = textModifier,
      )
    }
  }
}

private const val MaxBadgedEpisodes = 99

private const val CoverBadgeScrimAlpha = 0.68f

@Composable
private fun LibraryItemCardInformation(
  item: LibraryItem,
  subtitle: String?,
  sharedTransitionKey: String,
  modifier: Modifier = Modifier,
  marqueeEnabled: Boolean = true,
) {
  ItemCardInformation(
    title = item.media.metadata.title,
    subtitle = subtitle
      ?: item.media.metadata.authorName // Books
      ?: item.media.metadata.author // Podcasts
      ?: item.media.metadata.authors.firstOrNull()?.name, // Book fallback
    sharedTransitionKey = sharedTransitionKey,
    marqueeEnabled = marqueeEnabled,
    modifier = modifier,
  )
}

@Composable
private fun LibraryItemCardInformation(
  item: LibraryItem,
  episode: PodcastEpisode,
  sharedTransitionKey: String,
  modifier: Modifier = Modifier,
  marqueeEnabled: Boolean = true,
) {
  ItemCardInformation(
    title = episode.title,
    subtitle = item.media.metadata.title,
    sharedTransitionKey = sharedTransitionKey,
    marqueeEnabled = marqueeEnabled,
    modifier = modifier,
  )
}

/**
 * The title and subtitle lines under an item card's cover; a null [title] or [subtitle] shows
 * the unknown title/author placeholder. A null [sharedTransitionKey] skips the title's
 * shared-bounds transition, for cards that don't navigate to an item.
 */
@Composable
fun ItemCardInformation(
  title: String?,
  subtitle: String?,
  modifier: Modifier = Modifier,
  sharedTransitionKey: String? = null,
  marqueeEnabled: Boolean = LocalItemCardMarquee.current,
) = SharedElementTransitionScope {
  val animationScope = findAnimatedScope(SharedElementTransitionScope.AnimatedScope.Navigation)

  val marqueeDwell = rememberCardMarqueeDwellMillis()

  val marqueeVelocity = remember {
    LibraryItemMarqueeVelocityRange.random().dp
  }

  Column(
    modifier.padding(
      vertical = 16.dp,
    ),
  ) {
    Text(
      text = title ?: stringResource(Res.string.unknown_library_title),
      style = MaterialTheme.typography.titleSmall,
      fontStyle = if (title == null) FontStyle.Italic else null,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .thenIfNotNull(sharedTransitionKey) { key ->
          thenIfNotNull(animationScope) { scope ->
            sharedBounds(
              sharedContentState = rememberSharedContentState(
                LibraryItemSharedTransitionKey(
                  id = key,
                  type = LibraryItemSharedTransitionKey.ElementType.Title,
                ),
              ),
              animatedVisibilityScope = scope,
            )
          }
        }
        .cardMarquee(marqueeEnabled, marqueeVelocity, marqueeDwell)
        .padding(horizontal = 16.dp),
    )
    Text(
      text = subtitle ?: stringResource(Res.string.unknown_author_name),
      style = MaterialTheme.typography.bodySmall,
      fontStyle = if (subtitle == null) FontStyle.Italic else null,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier
        .cardMarquee(marqueeEnabled, marqueeVelocity, marqueeDwell)
        .padding(horizontal = 16.dp),
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryItemCardEditingScrim(
  isSelectable: Boolean,
  selected: Boolean,
  modifier: Modifier = Modifier,
  shape: Shape = MaterialTheme.shapes.largeIncreased,
) {
  AnimatedVisibility(
    visible = isSelectable,
    modifier = modifier,
  ) {
    val selectedBorderAlpha by animateFloatAsState(if (selected) 1f else 0.75f)
    val selectedBorderSize by animateDpAsState(if (selected) 3.dp else 1.dp)
    val selectedBackgroundAlpha by animateFloatAsState(if (selected) 0.75f else 0.3f)

    Box(
      modifier = Modifier
        .clip(shape)
        .fillMaxSize()
        .background(
          color = MaterialTheme.colorScheme.secondaryContainer.copy(
            alpha = selectedBackgroundAlpha,
          ),
          shape = shape,
        )
        .border(
          width = selectedBorderSize,
          color = MaterialTheme.colorScheme.secondary.copy(
            alpha = selectedBorderAlpha,
          ),
          shape = shape,
        ),
    ) {
      Icon(
        if (selected) CampfireIcons.Rounded.CheckCircle else CampfireIcons.Rounded.Circle,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(16.dp),
      )
    }
  }
}

@Composable
fun MediaProgressBar(
  mediaProgress: MediaProgress,
  modifier: Modifier = Modifier,
  trackColor: Color = MaterialTheme.colorScheme.primaryContainer,
  progressColor: Color = MaterialTheme.colorScheme.primary,
  trackHeight: Dp = LargeProgressBarHeight,
) {
  Canvas(
    modifier = modifier
      .height(trackHeight),
  ) {
    // Draw Track
    drawRect(
      color = trackColor,
      size = size,
      alpha = ProgressBarAlpha,
    )

    val cornerRadiusPx = trackHeight.toPx() / 2f
    val progressSize = size.copy(
      width = (size.width * mediaProgress.actualProgress) + cornerRadiusPx,
    )
    drawRoundRect(
      color = progressColor,
      topLeft = Offset(x = -cornerRadiusPx, y = 0f),
      size = progressSize,
      cornerRadius = CornerRadius(cornerRadiusPx),
    )
  }
}

@Composable
fun MediaFinishedIndicator(
  modifier: Modifier = Modifier,
  size: Dp = 24.dp,
  contentColor: Color = Color.Green,
  containerColor: Color = MaterialTheme.colorScheme.surface,
) {
  Box(
    modifier = modifier
      .shadow(
        elevation = 1.dp,
        shape = CircleShape,
      )
      .background(
        color = containerColor,
        shape = CircleShape,
      ),
  ) {
    Icon(
      CampfireIcons.Rounded.FatCheck,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier
        .size(size),
    )
  }
}

@Composable
fun OfflineStatusIndicator(
  status: OfflineStatus,
  modifier: Modifier = Modifier,
  size: Dp = 18.dp,
  tint: Color = Color.White,
  failedTint: Color = MaterialTheme.colorScheme.error,
) {
  when (status) {
    OfflineStatus.None -> Unit
    is OfflineStatus.Downloading -> {
      CircularProgressIndicator(
        progress = { status.progress },
        strokeWidth = 3.dp,
        color = tint,
        modifier = modifier
          .size(size),
      )
    }

    OfflineStatus.Queued -> {
      CircularProgressIndicator(
        strokeWidth = 3.dp,
        color = tint,
        modifier = modifier
          .size(size),
      )
    }

    OfflineStatus.Available -> {
      Icon(
        CampfireIcons.Rounded.CloudDone,
        contentDescription = null,
        tint = tint,
        modifier = modifier
          .size(size),
      )
    }

    OfflineStatus.Failed -> {
      Icon(
        CampfireIcons.Rounded.Warning,
        contentDescription = null,
        tint = failedTint,
        modifier = modifier
          .size(size),
      )
    }
  }
}

/**
 * The theme's error red for drawing on a cover badge's scrim, which is dark whatever the theme:
 * the lighter of its error and error container, as a light theme's error is too dark to read
 * there.
 */
@Composable
private fun coverBadgeErrorColor(): Color {
  val colorScheme = MaterialTheme.colorScheme
  return maxOf(colorScheme.error, colorScheme.errorContainer, compareBy { it.luminance() })
}

private val LibraryItemMarqueeVelocityRange = 30..40

val SmallProgressBarHeight = 4.dp
val LargeProgressBarHeight = 6.dp
private const val ProgressBarAlpha = 0.5f
