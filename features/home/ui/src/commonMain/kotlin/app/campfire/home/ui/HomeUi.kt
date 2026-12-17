// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.CampfireWindowInsets
import app.campfire.common.compose.SystemSideInsets
import app.campfire.common.compose.glass.LocalGlassBackdrop
import app.campfire.common.compose.glass.glassSource
import app.campfire.common.compose.glass.rememberGlassBackdrop
import app.campfire.common.compose.tracing.TraceEffect
import app.campfire.common.compose.widgets.CampfireLoadingIndicator
import app.campfire.common.compose.widgets.EmptyState
import app.campfire.common.compose.widgets.ErrorListState
import app.campfire.common.compose.widgets.LoadingListState
import app.campfire.common.compose.widgets.randomEmptyMessage
import app.campfire.common.screens.HomeScreen
import app.campfire.core.di.UserScope
import app.campfire.core.model.Author
import app.campfire.core.model.LibraryItem
import app.campfire.core.model.LibraryItemId
import app.campfire.core.model.MediaProgress
import app.campfire.core.model.PodcastEpisodeId
import app.campfire.core.model.Series
import app.campfire.core.model.ShelfEntity
import app.campfire.core.offline.OfflineStatus
import app.campfire.home.api.FeedResponse
import app.campfire.home.ui.composables.ShelfListItem
import app.campfire.offline.statusOf
import app.campfire.ui.appbar.CampfireAppBar
import app.campfire.ui.navigation.bar.AttachScrollBehaviorToLocalNavigationBar
import app.campfire.user.api.MediaProgressKey
import campfire.features.home.ui.generated.resources.Res
import campfire.features.home.ui.generated.resources.home_feed_load_error
import com.slack.circuit.codegen.annotations.CircuitInject
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@CircuitInject(HomeScreen::class, UserScope::class)
@Composable
fun HomeScreen(
  state: HomeUiState,
  campfireAppbar: CampfireAppBar,
  modifier: Modifier = Modifier,
) {
  val appBarBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
  AttachScrollBehaviorToLocalNavigationBar(appBarBehavior)

  TraceEffect("Home")

  val backdrop = rememberGlassBackdrop()

  Scaffold(
    topBar = {
      // Injected appbar that injects its own presenter to consistently load its state
      // across multiple services.
      CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        campfireAppbar(
          Modifier,
          appBarBehavior,
        )
      }
    },
    modifier = modifier.nestedScroll(appBarBehavior.nestedScrollConnection),
    // Shelves scroll sideways, so on iOS they run on under whatever the system keeps at the side, and
    // pad their own content clear of it
    contentWindowInsets = CampfireWindowInsets.exclude(SystemSideInsets),
  ) { paddingValues ->
    val pullToRefreshState = rememberPullToRefreshState()
    PullToRefreshBox(
      isRefreshing = state.isRefreshing,
      onRefresh = { state.eventSink(HomeUiEvent.Refresh) },
      state = pullToRefreshState,
      modifier = Modifier
        .fillMaxSize()
        .glassSource(backdrop),
      indicator = {
        CampfireLoadingIndicator(
          state = pullToRefreshState,
          isRefreshing = state.isRefreshing,
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = paddingValues.calculateTopPadding()),
        )
      },
    ) {
      when (val feed = state.homeFeed) {
        FeedResponse.Loading -> LoadingListState(
          Modifier
            .padding(paddingValues)
            .windowInsetsPadding(SystemSideInsets),
        )
        is FeedResponse.Error -> {
          val reason = when (feed) {
            is FeedResponse.Error.Exception ->
              feed.error.message
                ?: feed.error::class.simpleName
                ?: "<Unknown error>"

            is FeedResponse.Error.Message -> feed.message
          }
          ErrorListState(
            stringResource(Res.string.home_feed_load_error, reason),
            modifier = Modifier
              .padding(paddingValues)
              .windowInsetsPadding(SystemSideInsets),
          )
        }

        is FeedResponse.Success -> if (state.homeFeed.data.isEmpty()) {
          EmptyState(randomEmptyMessage())
        } else {
          // Capture only what each callback reads: a lambda capturing the whole state is rebuilt on
          // every state change, and every shelf and card it reaches then recomposes
          val offlineStates = state.offlineStates
          val progressStates = state.progressStates
          val eventSink = state.eventSink
          LoadedState(
            shelves = state.homeFeed.data,
            offlineStatus = { libraryItemId, podcastEpisodeId ->
              offlineStates.statusOf(libraryItemId, podcastEpisodeId)
            },
            progressStatus = { libraryItemId, podcastEpisodeId ->
              progressStates[MediaProgressKey(libraryItemId, podcastEpisodeId)]
            },
            contentPadding = paddingValues,
            modifier = Modifier.fillMaxSize(),
            onViewAllUpcomingClick = { eventSink(HomeUiEvent.OpenUpcomingScreen) },
            onItemClick = { shelf, item ->
              when (item) {
                is LibraryItem -> eventSink(
                  HomeUiEvent.OpenLibraryItem(item, item.id + shelf.id),
                )

                is Author -> eventSink(HomeUiEvent.OpenAuthor(item))
                is Series -> eventSink(HomeUiEvent.OpenSeries(item))

                is ShelfEntity.UpcomingBookShelfEntry -> item.providerUrl?.let { url ->
                  eventSink(HomeUiEvent.OpenUpcomingBook(url))
                }

                is ShelfEntity.EpisodeShelfEntry -> eventSink(
                  HomeUiEvent.OpenLibraryItemWithEpisode(
                    item = item.libraryItem,
                    episodeId = item.recentEpisode.id,
                    sharedTransitionKey = item.transitionKey + shelf.id,
                  ),
                )
                else -> Unit
              }
            },
          )
        }
      }
    }
  }
}

@Composable
private fun LoadedState(
  shelves: List<UiShelf<ShelfEntity>>,
  offlineStatus: (LibraryItemId, PodcastEpisodeId?) -> OfflineStatus,
  progressStatus: (LibraryItemId, PodcastEpisodeId?) -> MediaProgress?,
  onItemClick: (UiShelf<*>, Any) -> Unit,
  onViewAllUpcomingClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentPadding: PaddingValues = PaddingValues(),
  state: LazyListState = rememberLazyListState(),
) {
  val sidePadding = SystemSideInsets.asPaddingValues()

  LazyColumn(
    state = state,
    modifier = modifier,
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Keyed so a shelf keeps its own row (and scroll position) when shelves above it come or go
    items(shelves, key = { it.id }) { shelf ->
      ShelfListItem(
        shelf = shelf,
        onItemClick = { onItemClick(shelf, it) },
        onViewAllUpcomingClick = onViewAllUpcomingClick,
        offlineStatus = offlineStatus,
        progressStatus = progressStatus,
        sidePadding = sidePadding,
      )
    }
  }
}
