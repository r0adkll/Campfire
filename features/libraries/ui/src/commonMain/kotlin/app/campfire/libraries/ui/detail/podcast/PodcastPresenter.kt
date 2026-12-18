// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.libraries.ui.detail.podcast

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.campfire.analytics.Analytics
import app.campfire.analytics.events.ActionEvent
import app.campfire.analytics.events.Click
import app.campfire.audioplayer.PlaybackController
import app.campfire.audioplayer.history.PlaybackHistoryRecorder
import app.campfire.audioplayer.history.recordFinished
import app.campfire.common.compose.layout.LocalSnackBarHost
import app.campfire.common.compose.message.showAddedToQueue
import app.campfire.common.compose.message.showEpisodeDeleted
import app.campfire.common.compose.message.showEpisodeNotDeleted
import app.campfire.common.compose.message.showRemovedFromQueue
import app.campfire.core.coroutines.CoroutineScopeHolder
import app.campfire.core.di.UserScope
import app.campfire.core.di.qualifier.ForScope
import app.campfire.core.logging.bark
import app.campfire.core.model.LibraryItem
import app.campfire.core.model.Media
import app.campfire.core.model.MediaProgress
import app.campfire.core.model.PodcastEpisodeId
import app.campfire.core.model.User
import app.campfire.libraries.api.ItemChangeNotAllowedException
import app.campfire.libraries.api.screen.LibraryItemScreen
import app.campfire.libraries.ui.detail.AbstractLibraryItemPresenter
import app.campfire.libraries.ui.detail.ContentUiState
import app.campfire.libraries.ui.detail.LibraryItemUiEvent
import app.campfire.libraries.ui.detail.composables.slots.ChipsSlot
import app.campfire.libraries.ui.detail.composables.slots.ChipsTitle
import app.campfire.libraries.ui.detail.composables.slots.ContentSlot
import app.campfire.libraries.ui.detail.composables.slots.CoverImageSlot
import app.campfire.libraries.ui.detail.composables.slots.DownloadingEpisodesSlot
import app.campfire.libraries.ui.detail.composables.slots.EpisodeHeaderSlot
import app.campfire.libraries.ui.detail.composables.slots.EpisodeSlot
import app.campfire.libraries.ui.detail.composables.slots.SpacerSlot
import app.campfire.libraries.ui.detail.composables.slots.SplitAttributionSlot
import app.campfire.libraries.ui.detail.composables.slots.SummarySlot
import app.campfire.libraries.ui.detail.composables.slots.TitleSlot
import app.campfire.libraries.ui.detail.podcast.episode.showPodcastEpisodeBottomSheet
import app.campfire.offline.Download
import app.campfire.offline.DownloadContent
import app.campfire.offline.Downloads
import app.campfire.offline.download
import app.campfire.playlists.api.dialog.AddToPlaylistDialog
import app.campfire.podcasts.api.PodcastsRepository
import app.campfire.podcasts.api.RemoteEpisodeDownloadTracker
import app.campfire.podcasts.api.screen.FindEpisodesScreen
import app.campfire.podcasts.api.screen.PodcastDownloadQueueScreen
import app.campfire.sessions.api.PlayingItem
import app.campfire.sessions.api.SessionQueue
import app.campfire.sessions.api.SessionsRepository
import app.campfire.settings.api.LibraryViewSettings
import app.campfire.user.api.MediaProgressKey
import app.campfire.user.api.MediaProgressRepository
import app.campfire.user.api.UserRepository
import campfire.features.libraries.ui.generated.resources.Res
import campfire.features.libraries.ui.generated.resources.genres_title
import campfire.features.libraries.ui.generated.resources.tags_title
import com.slack.circuit.overlay.LocalOverlayHost
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Inject
class PodcastPresenter(
  private val analytics: Analytics,
  private val userRepository: UserRepository,
  private val sessionsRepository: SessionsRepository,
  private val mediaProgressRepository: MediaProgressRepository,
  private val playbackHistoryRecorder: PlaybackHistoryRecorder,
  private val playbackController: PlaybackController,
  private val sessionQueue: SessionQueue,
  private val downloads: Downloads,
  private val libraryViewSettings: LibraryViewSettings,
  private val addToPlaylistDialog: AddToPlaylistDialog,
  private val remoteEpisodeDownloadTracker: RemoteEpisodeDownloadTracker,
  private val podcastsRepository: PodcastsRepository,
  @ForScope(UserScope::class) private val coroutineScopeHolder: CoroutineScopeHolder,
) : AbstractLibraryItemPresenter {

  @Composable
  override fun present(
    screen: LibraryItemScreen,
    navigator: Navigator,
    libraryItem: LibraryItem,
  ): ContentUiState {
    val scope = rememberCoroutineScope()
    val overlayHost = LocalOverlayHost.current

    val currentUser by userRepository.userFlow.collectAsState()

    // Only which item is playing: the session itself changes with every saved position, and
    // each change would rebuild every episode's slot
    val playingItem by remember {
      sessionsRepository.observePlayingItem()
    }.collectAsState(null)

    // Only this podcast's progress, so a book playing elsewhere doesn't rebuild every episode slot
    // each time it saves its position
    val mediaProgress by remember(libraryItem.id) {
      mediaProgressRepository.observeAllProgress()
        .map { all ->
          all.filter { it.libraryItemId == libraryItem.id }
            .associateBy { progress -> MediaProgressKey(progress) }
        }
        .distinctUntilChanged()
    }.collectAsState(emptyMap())

    val podcastEpisodes = remember(libraryItem) {
      (libraryItem.media as? Media.Podcast)?.episodes.orEmpty()
    }

    val episodeDownloads by remember(libraryItem, podcastEpisodes) {
      downloads.observe(podcastEpisodes.map { DownloadContent.Episode(libraryItem.id, it.id) }.toSet())
        .map { all ->
          all.values.mapNotNull { download ->
            (download.content as? DownloadContent.Episode)?.let { it.episodeId to download }
          }.toMap()
        }
    }.collectAsState(emptyMap())

    val remoteDownloadCount by remember(libraryItem.id) {
      remoteEpisodeDownloadTracker.observe(libraryItem.id).map { it.size }
    }.collectAsState(0)

    val showConfirmDownloadDialog by remember {
      libraryViewSettings.observeShowConfirmDownload()
    }.collectAsState()

    val deleteEpisodeFileByDefault by remember {
      libraryViewSettings.observeDeleteEpisodeFilesByDefault()
    }.collectAsState()

    // Only this podcast's queued episodes, so queueing another item doesn't rebuild every slot
    val queuedEpisodeIds by remember(libraryItem.id) {
      sessionQueue.observeAll()
        .map { entries ->
          entries.filter { it.libraryItemId == libraryItem.id }.mapNotNullTo(HashSet()) { it.episodeId }
        }
        .distinctUntilChanged()
    }.collectAsState(emptySet())

    // The app's own snackbar, so queueing tells what it did without passing it through the state
    val snackbarHost = LocalSnackBarHost.current

    val slots = buildSlots(
      user = currentUser,
      libraryItem = libraryItem,
      playingItem = playingItem,
      mediaProgress = mediaProgress,
      queuedEpisodeIds = queuedEpisodeIds,
      episodeDownloads = episodeDownloads,
      remoteDownloadCount = remoteDownloadCount,
      showConfirmDownloadDialog = showConfirmDownloadDialog,
      deleteEpisodeFileByDefault = deleteEpisodeFileByDefault,
      addToPlaylistDialog = addToPlaylistDialog,
      sharedTransitionKey = screen.sharedTransitionKey,
    )

    // If we launch the screen with a targeted episode, open the drawer details
    var hasShownEpisode by rememberRetained { mutableStateOf(false) }
    val podcastEpisode by remember {
      derivedStateOf {
        val podcastMedia = libraryItem.media as Media.Podcast
        podcastMedia.episodes
          .find { it.id == screen.episodeId }
      }
    }

    LaunchedEffect(podcastEpisode) {
      if (podcastEpisode != null && !hasShownEpisode) {
        hasShownEpisode = true
        overlayHost.showPodcastEpisodeBottomSheet(libraryItem, podcastEpisode!!)
      }
    }

    return ContentUiState(
      slots = slots,
      eventSink = { event ->
        when (event) {
          is LibraryItemUiEvent.OpenEpisode -> {
            scope.launch {
              overlayHost.showPodcastEpisodeBottomSheet(libraryItem, event.episode)
            }
          }

          is LibraryItemUiEvent.PlayEpisodeClick -> {
            analytics.send(ActionEvent("play_item", Click))
            playbackController.startSession(
              itemId = libraryItem.id,
              episodeId = event.episode.id,
            )
          }

          is LibraryItemUiEvent.MarkEpisodeFinished -> {
            analytics.send(ActionEvent("mark_episode_finished", Click))
            val episode = event.episode

            // Only stop playback if this episode is the one currently playing.
            if (
              playingItem?.matches(episode.libraryItemId, episode.id) == true
            ) {
              playbackController.stopSession(
                itemId = episode.libraryItemId,
                episodeId = episode.id,
              )
            }

            scope.launch {
              sessionsRepository.markDeleted(episode.libraryItemId, episode.id)
              mediaProgressRepository.markFinished(episode.libraryItemId, episode.id)
              playbackHistoryRecorder.recordFinished(episode.libraryItemId, episode.duration, episode.id)
            }
          }

          is LibraryItemUiEvent.MarkEpisodeNotFinished -> {
            analytics.send(ActionEvent("mark_episode_not_finished", Click))
            val episode = event.episode
            scope.launch {
              mediaProgressRepository.markNotFinished(episode.libraryItemId, episode.id)
            }
          }

          is LibraryItemUiEvent.AddEpisodeToQueue -> {
            analytics.send(ActionEvent("add_episode_to_queue", Click))
            val episode = event.episode
            scope.launch {
              sessionQueue.add(libraryItem.id, episode.id)
              if (snackbarHost.showAddedToQueue()) {
                sessionQueue.remove(libraryItem.id, episode.id)
              }
            }
          }

          is LibraryItemUiEvent.RemoveEpisodeFromQueue -> {
            analytics.send(ActionEvent("remove_episode_from_queue", Click))
            val episode = event.episode
            scope.launch {
              val index = sessionQueue.remove(libraryItem.id, episode.id) ?: return@launch
              if (snackbarHost.showRemovedFromQueue()) {
                sessionQueue.insert(libraryItem.id, episode.id, index)
              }
            }
          }

          LibraryItemUiEvent.FindEpisodes -> {
            analytics.send(ActionEvent("find_episodes", Click))
            navigator.goTo(FindEpisodesScreen(libraryItem.id))
          }

          LibraryItemUiEvent.OpenServerDownloadQueue -> {
            analytics.send(ActionEvent("podcast_open_downloads", Click))
            navigator.goTo(PodcastDownloadQueueScreen)
          }

          is LibraryItemUiEvent.DownloadEpisodeClick -> {
            if (!currentUser.canDownload) return@ContentUiState
            analytics.send(ActionEvent("download_episode", Click))
            libraryViewSettings.showConfirmDownload = !event.doNotShowAgain
            downloads.download(DownloadContent.Episode(libraryItem.id, event.episode.id))
          }

          is LibraryItemUiEvent.RemoveEpisodeDownloadClick -> {
            analytics.send(ActionEvent("delete_episode_download", Click))
            downloads.delete(DownloadContent.Episode(libraryItem.id, event.episode.id))
          }

          is LibraryItemUiEvent.DeleteEpisode -> {
            if (!currentUser.canDeleteItems) return@ContentUiState
            analytics.send(ActionEvent("delete_episode", Click, if (event.hardDelete) "hard" else "soft"))
            // The next delete starts from this one's choice
            libraryViewSettings.deleteEpisodeFilesByDefault = event.hardDelete
            val episode = event.episode
            // Runs on past this screen, should it be left before the server answers
            coroutineScopeHolder.get().launch {
              podcastsRepository.deleteEpisode(libraryItem.id, episode.id, event.hardDelete)
                .onSuccess { snackbarHost.showEpisodeDeleted(episode.title, event.hardDelete) }
                .onFailure { error ->
                  bark(throwable = error) { "Failed to delete episode ${episode.id}" }
                  snackbarHost.showEpisodeNotDeleted(notAllowed = error is ItemChangeNotAllowedException)
                }
            }
          }

          is LibraryItemUiEvent.StopEpisodeDownloadClick -> {
            analytics.send(ActionEvent("stop_episode_download", Click))
            downloads.stop(DownloadContent.Episode(libraryItem.id, event.episode.id))
          }

          else -> Unit
        }
      },
    )
  }
}

@Composable
private fun buildSlots(
  user: User,
  libraryItem: LibraryItem,
  playingItem: PlayingItem?,
  mediaProgress: Map<MediaProgressKey, MediaProgress>,
  queuedEpisodeIds: Set<PodcastEpisodeId>,
  episodeDownloads: Map<PodcastEpisodeId, Download>,
  remoteDownloadCount: Int,
  showConfirmDownloadDialog: Boolean,
  deleteEpisodeFileByDefault: Boolean,
  addToPlaylistDialog: AddToPlaylistDialog,
  sharedTransitionKey: String,
): List<ContentSlot> = buildList {
  this += CoverImageSlot(
    imageUrl = libraryItem.media.coverImageUrl,
    contentDescription = libraryItem.media.metadata.title,
    sharedTransitionKey = sharedTransitionKey,
    libraryId = libraryItem.libraryId,
  )

  this += TitleSlot(
    libraryItem = libraryItem,
    sharedTransitionKey = sharedTransitionKey,
  )

  this += SplitAttributionSlot(
    leftLabel = { "By" },
    leftAttributions = libraryItem.media.metadata.author?.let { listOf(it) } ?: emptyList(),
    rightLabel = { "Type" },
    rightAttributions = libraryItem.media.metadata.podcastType?.let { listOf(it) } ?: emptyList(),
  )

  if (remoteDownloadCount > 0) {
    this += SpacerSlot.medium("remote_downloads_spacer")
    this += DownloadingEpisodesSlot(count = remoteDownloadCount)
  }

  val podcastMedia = libraryItem.media as Media.Podcast
  podcastMedia.metadata.description?.let { desc ->
    this += SpacerSlot.medium("summary_spacer")
    this += SummarySlot(
      description = desc,
      publisher = libraryItem.media.metadata.publisher,
      publishedYear = libraryItem.media.metadata.publishedYear,
    )
  }

  podcastMedia.metadata.genres.takeIf { it.isNotEmpty() }?.let { genres ->
    this += SpacerSlot.medium("genres_spacer")
    this += ChipsSlot(
      title = ChipsTitle(Res.plurals.genres_title, genres.size),
      chips = genres,
    )
  }

  podcastMedia.tags.takeIf { it.isNotEmpty() }?.let { tags ->
    this += SpacerSlot.medium("tags_spacer")
    this += ChipsSlot(
      title = ChipsTitle(Res.plurals.tags_title, tags.size),
      chips = tags,
    )
  }

  if (podcastMedia.episodes.isNotEmpty()) {
    this += SpacerSlot.large("chapters_spacer")
    this += EpisodeHeaderSlot(
      episodeCount = podcastMedia.episodes.count(),
      showFindEpisodes = user.type == User.Type.Admin ||
        user.type == User.Type.Root,
    )

    this += podcastMedia.episodes.mapIndexed { index, episode ->
      val progress = mediaProgress[MediaProgressKey(episode.libraryItemId, episode.id)]
      EpisodeSlot(
        libraryItem = libraryItem,
        media = podcastMedia,
        episode = episode,
        progress = progress,
        isCurrentSession = playingItem?.matches(episode.libraryItemId, episode.id) == true,
        isQueued = episode.id in queuedEpisodeIds,
        offlineDownload = episodeDownloads[episode.id],
        canDownload = user.canDownload,
        canDelete = user.canDeleteItems,
        deleteFileByDefault = deleteEpisodeFileByDefault,
        showConfirmDownloadDialog = showConfirmDownloadDialog,
        addToPlaylistDialog = addToPlaylistDialog,
        isFirst = index == 0,
        isLast = index == podcastMedia.episodes.lastIndex,
      )
    }
  }
}
