// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.libraries.ui.paged

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import app.campfire.common.compose.CampfireWindowInsets
import app.campfire.common.compose.OverlappedNavigationBarInsets
import app.campfire.common.compose.extensions.plus
import app.campfire.common.compose.glass.LocalGlassBackdrop
import app.campfire.common.compose.glass.glassSource
import app.campfire.common.compose.glass.rememberGlassBackdrop
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.rounded.Podcasts
import app.campfire.common.compose.layout.DefaultAdaptiveColumnSize
import app.campfire.common.compose.layout.DenseAdaptiveColumnSize
import app.campfire.common.compose.layout.LazyCampfireGrid
import app.campfire.common.compose.util.withDensity
import app.campfire.common.compose.widgets.ContentPagingScaffold
import app.campfire.common.compose.widgets.ContentPagingScaffoldScope
import app.campfire.common.compose.widgets.FilterBar
import app.campfire.common.compose.widgets.LibraryItemCard
import app.campfire.common.compose.widgets.LibraryItemListItem
import app.campfire.common.compose.widgets.ServerDownloadsBanner
import app.campfire.core.di.UserScope
import app.campfire.core.filter.ContentFilter
import app.campfire.core.model.LibraryItem
import app.campfire.core.model.LibraryItemId
import app.campfire.core.model.MediaProgress
import app.campfire.core.model.preview.libraryItem
import app.campfire.core.settings.ContentSortMode
import app.campfire.core.settings.ItemDisplayState
import app.campfire.core.settings.SortDirection
import app.campfire.filters.ContentFilterResult
import app.campfire.filters.ContentFilterUi
import app.campfire.filters.SortModeUi
import app.campfire.libraries.api.screen.LibraryScreen
import app.campfire.offline.ItemDownloads
import app.campfire.offline.statusOf
import app.campfire.ui.appbar.CampfireAppBar
import app.campfire.ui.navigation.bar.AttachScrollBehaviorToLocalNavigationBar
import app.campfire.ui.navigation.bar.CampfireNavigationBarWindowInsets
import campfire.features.libraries.ui.generated.resources.Res
import campfire.features.libraries.ui.generated.resources.action_add_podcast
import campfire.features.libraries.ui.generated.resources.empty_library_items_message
import campfire.features.libraries.ui.generated.resources.filter_bar_book_count
import campfire.features.libraries.ui.generated.resources.filter_bar_show_count
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.overlay.LocalOverlayHost
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@CircuitInject(LibraryScreen::class, UserScope::class)
@Composable
fun LibraryUi(
  state: LibraryUiState,
  campfireAppBar: CampfireAppBar,
  contentFilterUi: ContentFilterUi,
  sortModeUi: SortModeUi,
  modifier: Modifier = Modifier,
) {
  val coroutineScope = rememberCoroutineScope()
  val overlayHost by rememberUpdatedState(LocalOverlayHost.current)

  val appBarBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
  AttachScrollBehaviorToLocalNavigationBar(appBarBehavior)

  val listState = rememberLazyListState()
  val gridState = rememberLazyGridState()
  val backdrop = rememberGlassBackdrop()

  Scaffold(
    topBar = {
      // Injected appbar that injects its own presenter to consistently load its state
      // across multiple services.
      CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        campfireAppBar(
          Modifier,
          appBarBehavior,
        )
      }
    },
    floatingActionButton = {
      val bottomMargin = withDensity { 16.dp.roundToPx() }
      AnimatedVisibility(
        visible = state.canAddPodcasts,
        enter = slideInVertically { it + bottomMargin },
        exit = slideOutVertically { it + bottomMargin },
      ) {
        val gridExpanded by remember {
          derivedStateOf {
            gridState.firstVisibleItemIndex == 0 &&
              gridState.firstVisibleItemScrollOffset < 50
          }
        }
        val listExpanded by remember {
          derivedStateOf {
            listState.firstVisibleItemIndex == 0 &&
              listState.firstVisibleItemScrollOffset < 50
          }
        }
        SmallExtendedFloatingActionButton(
          expanded = gridExpanded || listExpanded,
          text = { Text(stringResource(Res.string.action_add_podcast)) },
          icon = { Icon(CampfireIcons.Rounded.Podcasts, null) },
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          onClick = { state.eventSink(LibraryUiEvent.AddPodcastClick) },
        )
      }
    },
    modifier = modifier.nestedScroll(appBarBehavior.nestedScrollConnection),
    contentWindowInsets = CampfireWindowInsets
      .exclude(OverlappedNavigationBarInsets)
      .add(CampfireNavigationBarWindowInsets),
  ) { paddingValues ->
    // Capture only what each callback reads: a lambda capturing the whole state is rebuilt on every
    // state change, and every card it reaches then recomposes
    val eventSink = state.eventSink
    val totalItemCount = state.totalItemCount
    val isPodcastLibrary = state.isPodcastLibrary
    val filter = state.filter
    val sort = state.sort
    LoadedContent(
      modifier = Modifier.glassSource(backdrop),
      count = { ItemCount(totalItemCount, isPodcastLibrary) },
      lazyPagingItems = state.lazyPagingItems,
      offlineStates = state.offlineStates,
      progress = state.progress,
      unfinishedEpisodes = state.unfinishedEpisodes,
      // Podcast libraries keep a slot for the banner even while it's hidden, see LibraryGrid
      serverDownloadCount = state.serverDownloadCount.takeIf { state.isPodcastLibrary },
      onServerDownloadsClick = { eventSink(LibraryUiEvent.ServerDownloadsClick) },
      onItemClick = { eventSink(LibraryUiEvent.ItemClick(it)) },
      itemDisplayState = state.itemDisplayState,
      onDisplayStateClick = { eventSink(LibraryUiEvent.ToggleItemDisplayState) },
      filter = filter,
      onFilterClick = {
        coroutineScope.launch {
          val result = contentFilterUi.showContentFilterBottomSheet(
            overlayHost = overlayHost,
            current = filter,
            allowedCategories = contentFilterUi.libraryItemFilterCategories,
          )
          if (result is ContentFilterResult.Selected) {
            eventSink(LibraryUiEvent.ItemFilterSelected(result.filter))
          }
        }
      },
      sortMode = sort.mode,
      sortDirection = sort.direction,
      onSortClick = {
        coroutineScope.launch {
          val updatedSortMode = sortModeUi.showContentSortModeBottomSheet(
            overlayHost,
            sort.mode,
            sort.direction,
            sort.config,
          )
          if (updatedSortMode != null) {
            eventSink(LibraryUiEvent.SortModeSelected(updatedSortMode))
          }
        }
      },
      contentPadding = paddingValues,
      listState = listState,
      gridState = gridState,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoadedContent(
  count: @Composable () -> Unit,
  lazyPagingItems: LazyPagingItems<LibraryItem>,
  offlineStates: Map<LibraryItemId, ItemDownloads>,
  progress: Map<LibraryItemId, MediaProgress>?,
  unfinishedEpisodes: Map<LibraryItemId, Int>,
  serverDownloadCount: Int?,
  onServerDownloadsClick: () -> Unit,
  onItemClick: (LibraryItem) -> Unit,
  itemDisplayState: ItemDisplayState,
  onDisplayStateClick: () -> Unit,
  filter: ContentFilter?,
  onFilterClick: () -> Unit,
  sortMode: ContentSortMode,
  sortDirection: SortDirection,
  onSortClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
  listState: LazyListState = rememberLazyListState(),
  gridState: LazyGridState = rememberLazyGridState(),
) {
  // Scaffold's padding changes every frame the bottom bars slide; only follow the top edge here
  val indicatorPadding by remember(contentPadding) {
    derivedStateOf { contentPadding.calculateTopPadding() }
  }

  ContentPagingScaffold(
    modifier = modifier,
    lazyPagingItems = lazyPagingItems,
    emptyMessage = stringResource(Res.string.empty_library_items_message),
    indicatorPadding = indicatorPadding,
  ) {
    when (itemDisplayState) {
      ItemDisplayState.List -> LibraryList(
        count = count,
        items = lazyPagingItems,
        offlineStates = offlineStates,
        progress = progress,
        unfinishedEpisodes = unfinishedEpisodes,
        serverDownloadCount = serverDownloadCount,
        onServerDownloadsClick = onServerDownloadsClick,
        onItemClick = onItemClick,
        itemDisplayState = itemDisplayState,
        onDisplayStateClick = onDisplayStateClick,
        filter = filter,
        onFilterClick = onFilterClick,
        sortMode = sortMode,
        sortDirection = sortDirection,
        onSortClick = onSortClick,
        contentPadding = contentPadding,
        state = listState,
      )

      ItemDisplayState.GridDense,
      ItemDisplayState.Grid,
      -> LibraryGrid(
        count = count,
        items = lazyPagingItems,
        offlineStates = offlineStates,
        progress = progress,
        unfinishedEpisodes = unfinishedEpisodes,
        serverDownloadCount = serverDownloadCount,
        onServerDownloadsClick = onServerDownloadsClick,
        onItemClick = onItemClick,
        itemDisplayState = itemDisplayState,
        onDisplayStateClick = onDisplayStateClick,
        filter = filter,
        onFilterClick = onFilterClick,
        sortMode = sortMode,
        sortDirection = sortDirection,
        onSortClick = onSortClick,
        contentPadding = contentPadding + PaddingValues(
          horizontal = 16.dp,
        ),
        state = gridState,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ContentPagingScaffoldScope.LibraryGrid(
  count: @Composable () -> Unit,
  items: LazyPagingItems<LibraryItem>,
  offlineStates: Map<LibraryItemId, ItemDownloads>,
  progress: Map<LibraryItemId, MediaProgress>?,
  unfinishedEpisodes: Map<LibraryItemId, Int>,
  serverDownloadCount: Int?,
  onServerDownloadsClick: () -> Unit,
  onItemClick: (LibraryItem) -> Unit,
  itemDisplayState: ItemDisplayState,
  onDisplayStateClick: () -> Unit,
  filter: ContentFilter?,
  onFilterClick: () -> Unit,
  sortMode: ContentSortMode,
  sortDirection: SortDirection,
  onSortClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
  state: LazyGridState = rememberLazyGridState(),
) {
  LazyCampfireGrid(
    state = state,
    modifier = modifier,
    contentPadding = contentPadding,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    columns = when (itemDisplayState) {
      ItemDisplayState.GridDense -> GridCells.Adaptive(DenseAdaptiveColumnSize)
      else -> GridCells.Adaptive(DefaultAdaptiveColumnSize)
    },
  ) {
    item(
      span = { GridItemSpan(this.maxLineSpan) },
      key = "filter-bar",
    ) {
      // The banner rides in the first item rather than an item of its own: a grid at its top stays
      // at its top as the banner appears, and while hidden it leaves no gap
      Column {
        if (serverDownloadCount != null) {
          AnimatedVisibility(visible = serverDownloadCount > 0) {
            ServerDownloadsBanner(
              count = serverDownloadCount,
              onClick = onServerDownloadsClick,
              modifier = Modifier.padding(top = 8.dp),
            )
          }
        }
        FilterBar(
          count = count,
          itemDisplayState = itemDisplayState,
          onDisplayStateClick = onDisplayStateClick,
          isFiltered = filter != null,
          onFilterClick = onFilterClick,
          sortMode = sortMode,
          sortDirection = sortDirection,
          onSortClick = onSortClick,
        )
      }
    }

    items(
      count = items.itemCount,
      key = items.itemKey { it.id },
      contentType = items.itemContentType { "library-item" },
    ) { index ->
      val item = items[index]
      if (item == null) {
        PlaceholderItem()
      } else {
        val offlineStatus = offlineStates.statusOf(item.id)
        LibraryItemCard(
          item = item,
          offlineStatus = offlineStatus,
          progress = progress.progressOf(item),
          unfinishedEpisodes = unfinishedEpisodes[item.id] ?: 0,
          onClick = { onItemClick(item) },
          modifier = Modifier.animateItem(),
          showInformation = itemDisplayState != ItemDisplayState.GridDense,
          shape = when (itemDisplayState) {
            ItemDisplayState.GridDense -> MaterialTheme.shapes.medium
            else -> MaterialTheme.shapes.largeIncreased
          },
        )
      }
    }

    appendingIndicatorItem()
  }
}

@Composable
private fun ContentPagingScaffoldScope.LibraryList(
  count: @Composable () -> Unit,
  items: LazyPagingItems<LibraryItem>,
  offlineStates: Map<LibraryItemId, ItemDownloads>,
  progress: Map<LibraryItemId, MediaProgress>?,
  unfinishedEpisodes: Map<LibraryItemId, Int>,
  serverDownloadCount: Int?,
  onServerDownloadsClick: () -> Unit,
  onItemClick: (LibraryItem) -> Unit,
  itemDisplayState: ItemDisplayState,
  onDisplayStateClick: () -> Unit,
  filter: ContentFilter?,
  onFilterClick: () -> Unit,
  sortMode: ContentSortMode,
  sortDirection: SortDirection,
  onSortClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
  state: LazyListState = rememberLazyListState(),
) {
  LazyColumn(
    state = state,
    contentPadding = contentPadding,
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Always the first item, collapsed while nothing downloads: a list at its top stays anchored
    // here and shows the banner as it appears. The filter bar is sticky, so the banner can't ride
    // in it as it does in the grid
    if (serverDownloadCount != null) {
      item(key = "server-downloads") {
        AnimatedVisibility(visible = serverDownloadCount > 0) {
          ServerDownloadsBanner(
            count = serverDownloadCount,
            onClick = onServerDownloadsClick,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
          )
        }
      }
    }

    stickyHeader(key = "filter-bar") {
      FilterBar(
        count = count,
        itemDisplayState = itemDisplayState,
        onDisplayStateClick = onDisplayStateClick,
        isFiltered = filter != null,
        onFilterClick = onFilterClick,
        sortMode = sortMode,
        sortDirection = sortDirection,
        onSortClick = onSortClick,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
      )
    }

    items(
      count = items.itemCount,
      key = items.itemKey { it.id },
      contentType = items.itemContentType { "library-item-list" },
    ) { index ->
      val item = items[index]
      if (item == null) {
        PlaceholderItem()
      } else {
        val offlineStatus = offlineStates.statusOf(item.id)
        LibraryItemListItem(
          libraryItem = item,
          onClick = {
            onItemClick(item)
          },
          offlineStatus = offlineStatus,
          mediaProgress = progress.progressOf(item),
          unfinishedEpisodes = unfinishedEpisodes[item.id] ?: 0,
          meta = item.listMeta(sortMode, filter),
          offersActions = true,
          modifier = Modifier
            .padding(
              horizontal = 16.dp,
            )
            .animateItem(),
        )
      }
    }

    appendingIndicatorItem()
  }
}

@Composable
private fun ItemCount(
  totalCount: Int,
  isPodcastLibrary: Boolean,
  modifier: Modifier = Modifier,
) {
  if (totalCount == INVALID_ITEM_COUNT) {
    Text("--", modifier)
  } else {
    val label = if (isPodcastLibrary) Res.plurals.filter_bar_show_count else Res.plurals.filter_bar_book_count
    Text(pluralStringResource(label, totalCount, totalCount), modifier)
  }
}
