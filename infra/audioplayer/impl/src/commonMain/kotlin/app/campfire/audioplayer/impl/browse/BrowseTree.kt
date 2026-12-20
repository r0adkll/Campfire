// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl.browse

import app.campfire.audioplayer.impl.offline.OfflineDownload
import app.campfire.audioplayer.impl.offline.OfflineDownloadManager
import app.campfire.author.api.AuthorRepository
import app.campfire.collections.api.CollectionsRepository
import app.campfire.core.di.UserScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.core.model.Author
import app.campfire.core.model.Collection
import app.campfire.core.model.CollectionId
import app.campfire.core.model.LibraryItem
import app.campfire.core.model.LibraryItemId
import app.campfire.core.model.Media
import app.campfire.core.model.MediaType
import app.campfire.core.model.Playlist
import app.campfire.core.model.PlaylistId
import app.campfire.core.model.PodcastEpisode
import app.campfire.core.model.Series
import app.campfire.core.model.SeriesId
import app.campfire.core.model.ShelfEntity
import app.campfire.core.model.loggableId
import app.campfire.home.api.FeedResponse
import app.campfire.home.api.HomeRepository
import app.campfire.libraries.api.LibraryItemRepository
import app.campfire.libraries.api.LibraryRepository
import app.campfire.playlists.api.PlaylistsRepository
import app.campfire.series.api.SeriesRepository
import app.campfire.settings.api.AndroidAutoCategory
import app.campfire.settings.api.AndroidAutoSettings
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One row of the library as a car shows it: Android Auto, Android Automotive and CarPlay all
 * browse the same [BrowseTree], and each maps these entries onto what its host can draw.
 */
sealed interface BrowseEntry {

  /** Handed back to [BrowseTree.children] to open a folder; for a playable entry, what to play. */
  val id: String

  /** The heading this entry sits under on a screen that groups its rows, such as a home shelf. */
  val groupTitle: String? get() = null

  /** A top-level category, the tabs of the car's browse screen. */
  data class Category(
    val category: AndroidAutoCategory,
    val isGridLayout: Boolean,
  ) : BrowseEntry {
    override val id: String = category.browseId
  }

  /**
   * A book, a podcast episode ([episode] set), or a podcast as the folder of its episodes
   * ([isFolder]).
   */
  data class Item(
    val item: LibraryItem,
    val episode: PodcastEpisode? = null,
    val download: OfflineDownload? = null,
    override val groupTitle: String? = null,
  ) : BrowseEntry {

    // Podcast items without a specific episode (library lists, downloads of a whole show)
    // present as browsable folders whose children are the podcast's episodes. The episode
    // listing re-fetches the full item, so this works even when this item's media is
    // minified and doesn't carry the episode list itself.
    val isFolder: Boolean = item.media is Media.Podcast && episode == null

    override val id: String = when {
      episode != null -> BrowseMediaId(item.id, episode.id).encoded()
      isFolder -> "$PODCAST_PREFIX${item.id}"
      else -> item.id
    }
  }

  data class SeriesFolder(
    val series: Series,
    override val groupTitle: String? = null,
  ) : BrowseEntry {
    override val id: String = "$SERIES_PREFIX${series.id}"

    /** The book whose cover stands for the series. */
    val coverItem: LibraryItem?
      get() = series.books
        ?.sortedBy { it.media.metadata.seriesSequence?.id }
        ?.firstOrNull()
  }

  data class AuthorFolder(
    val author: Author,
    override val groupTitle: String? = null,
  ) : BrowseEntry {
    override val id: String = "$AUTHORS_PREFIX${author.id}"
  }

  data class CollectionFolder(val collection: Collection) : BrowseEntry {
    override val id: String = "$COLLECTIONS_PREFIX${collection.id}"

    val coverItem: LibraryItem? get() = collection.books.firstOrNull()
  }

  data class PlaylistFolder(val playlist: Playlist) : BrowseEntry {
    override val id: String = "$PLAYLISTS_PREFIX${playlist.id}"

    val coverItem: LibraryItem? get() = playlist.items.firstOrNull()?.libraryItem
  }
}

/**
 * The signed-in account's library, laid out for browsing from a car.
 *
 * [children] of [ROOT_ID] are the categories the user left visible in the car settings that
 * apply to the active library; every other id comes from an entry this tree returned earlier.
 */
@Inject
@SingleIn(UserScope::class)
class BrowseTree(
  private val homeRepository: HomeRepository,
  private val libraryRepository: LibraryRepository,
  private val libraryItemRepository: LibraryItemRepository,
  private val seriesRepository: SeriesRepository,
  private val playlistsRepository: PlaylistsRepository,
  private val collectionsRepository: CollectionsRepository,
  private val authorRepository: AuthorRepository,
  private val offlineDownloadManager: OfflineDownloadManager,
  private val androidAutoSettings: AndroidAutoSettings,
) {

  /**
   * Emits when what [children] returns for the root or a category may have changed for a reason
   * other than the library's own content: the active library was switched, or the car category
   * settings were edited. Nothing is emitted for the state at collection time.
   */
  val invalidations: Flow<Unit>
    get() = combine(
      libraryRepository.observeCurrentLibrary(refresh = false)
        .map { it.id to it.mediaType }
        .distinctUntilChanged(),
      androidAutoSettings.observeCategoryConfigs(),
    ) { _, _ -> }
      .drop(1)

  suspend fun children(parentId: String): List<BrowseEntry> {
    return when (parentId) {
      ROOT_ID -> {
        val mediaType = currentMediaType()
        androidAutoSettings.observeCategoryConfigs().value
          .filter { it.visible && it.category.isAvailableFor(mediaType) }
          .map { BrowseEntry.Category(it.category, it.isGridLayout) }
      }

      HOME_ID -> loadHome()
      SHOWS_ID -> loadShows()
      SERIES_ID -> loadSeries()
      AUTHORS_ID -> loadAuthors()
      PLAYLISTS_ID -> loadPlaylists()
      COLLECTIONS_ID -> loadCollections()
      DOWNLOADS_ID -> loadDownloads()

      else -> when {
        parentId.startsWith(SERIES_PREFIX) -> getSeriesItems(parentId.removePrefix(SERIES_PREFIX))
        parentId.startsWith(PLAYLISTS_PREFIX) -> getPlaylistItems(parentId.removePrefix(PLAYLISTS_PREFIX))
        parentId.startsWith(COLLECTIONS_PREFIX) -> getCollectionItems(parentId.removePrefix(COLLECTIONS_PREFIX))
        parentId.startsWith(AUTHORS_PREFIX) -> getAuthorItems(parentId.removePrefix(AUTHORS_PREFIX))
        parentId.startsWith(PODCAST_PREFIX) -> getPodcastEpisodes(parentId.removePrefix(PODCAST_PREFIX))

        else -> emptyList()
      }
    }
  }

  /**
   * Resolve the active library's media type, falling back to [MediaType.Book] when nothing is
   * cached yet — a cold cache store stream may never emit.
   */
  private suspend fun currentMediaType(): MediaType {
    return withTimeoutOrNull(MediaTypeTimeout) {
      libraryRepository.observeCurrentLibrary(refresh = false).firstOrNull()?.mediaType
    } ?: MediaType.Book
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  private suspend fun loadHome(): List<BrowseEntry> {
    val homeFeed = homeRepository.observeHomeFeed()
      .filterNot { it is FeedResponse.Loading }
      .mapLatest {
        val shelves = it.dataOrNull ?: emptyList()
        shelves.associateWith { shelf ->
          homeRepository.observeShelf(shelf.id, shelf.type)
            .firstOrNull()
            ?: emptyList()
        }
      }
      .firstOrNull()
      ?: return emptyList()

    return homeFeed
      .flatMap { (shelf, items) ->
        items.mapNotNull { item ->
          when (item) {
            is LibraryItem -> BrowseEntry.Item(item, groupTitle = shelf.label)
            is Series -> BrowseEntry.SeriesFolder(item, groupTitle = shelf.label)
            is Author -> BrowseEntry.AuthorFolder(item, groupTitle = shelf.label)

            is ShelfEntity.EpisodeShelfEntry -> BrowseEntry.Item(
              item = item.libraryItem,
              episode = item.recentEpisode,
              groupTitle = shelf.label,
            )

            // Upcoming books can't be played from a car, so ignore them
            is ShelfEntity.UpcomingBookShelfEntry -> null
          }
        }
      }
  }

  private suspend fun loadShows(): List<BrowseEntry> {
    return libraryRepository.observeCurrentLibraryItems()
      .firstNonEmptyOrEmpty()
      .filter { it.media is Media.Podcast }
      .map { BrowseEntry.Item(it) }
  }

  private suspend fun loadSeries(): List<BrowseEntry> {
    return seriesRepository.observeAllSeries()
      .firstNonEmptyOrEmpty()
      .map { BrowseEntry.SeriesFolder(it) }
  }

  private suspend fun getSeriesItems(seriesId: SeriesId): List<BrowseEntry> {
    val items = seriesRepository.observeSeriesLibraryItems(seriesId)
      .firstOrNull()
      ?: return emptyList()

    return items.map { BrowseEntry.Item(it) }
  }

  private suspend fun loadAuthors(): List<BrowseEntry> {
    return authorRepository.observeAuthors()
      .firstNonEmptyOrEmpty()
      .map { BrowseEntry.AuthorFolder(it) }
  }

  private suspend fun getAuthorItems(authorId: String): List<BrowseEntry> {
    val items = authorRepository.observeAuthor(authorId)
      .firstOrNull()
      ?.libraryItems
      ?: return emptyList()

    return items.map { BrowseEntry.Item(it) }
  }

  private suspend fun loadPlaylists(): List<BrowseEntry> {
    return playlistsRepository.observeAllPlaylists()
      .firstNonEmptyOrEmpty()
      .map { BrowseEntry.PlaylistFolder(it) }
  }

  private suspend fun getPlaylistItems(playlistId: PlaylistId): List<BrowseEntry> {
    val items = playlistsRepository.observePlaylistItems(playlistId)
      .firstOrNull()
      ?: return emptyList()

    return items.map { BrowseEntry.Item(it.libraryItem, episode = it.episode) }
  }

  private suspend fun loadCollections(): List<BrowseEntry> {
    val collections = collectionsRepository.observeAllCollections().firstOrNull() ?: return emptyList()

    return collections.map { BrowseEntry.CollectionFolder(it) }
  }

  private suspend fun getCollectionItems(collectionId: CollectionId): List<BrowseEntry> {
    val items = collectionsRepository.observeCollectionItems(collectionId)
      .firstOrNull()
      ?: return emptyList()

    return items.map { BrowseEntry.Item(it) }
  }

  private suspend fun getPodcastEpisodes(libraryItemId: LibraryItemId): List<BrowseEntry> {
    return try {
      val item = libraryItemRepository.getLibraryItem(libraryItemId)
      (item.media as? Media.Podcast)
        ?.episodes
        .orEmpty()
        .sortedByDescending { it.publishedAtMillis ?: it.addedAtMillis }
        .map { episode -> BrowseEntry.Item(item, episode = episode) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      bark(LogPriority.ERROR, throwable = e) {
        "Unable to load episodes for ${libraryItemId.loggableId}"
      }
      emptyList()
    }
  }

  private suspend fun loadDownloads(): List<BrowseEntry> {
    val downloadItems = withTimeoutOrNull(LoadTimeout) {
      offlineDownloadManager.observeAll()
        .map { downloads ->
          downloads.associateWith { download ->
            libraryItemRepository.getLibraryItem(download.libraryItemId)
          }
        }
        .firstOrNull { it.isNotEmpty() }
    }.orEmpty()

    return downloadItems.map { (download, libraryItem) ->
      BrowseEntry.Item(
        item = libraryItem,
        download = download,
        episode = download.episodeId?.let { episodeId ->
          (libraryItem.media as? Media.Podcast)?.episodes?.find { it.id == episodeId }
        },
      )
    }
  }

  /**
   * Await the first non-empty emission, bounded so repositories whose flows never emit a
   * non-empty value (e.g. book-only concepts on a podcast library, or an empty playlist
   * list that Store suppresses) can't hang the browse request forever.
   */
  private suspend fun <T> Flow<List<T>>.firstNonEmptyOrEmpty(
    timeout: Duration = LoadTimeout,
  ): List<T> = withTimeoutOrNull(timeout) { firstOrNull { it.isNotEmpty() } }.orEmpty()

  companion object {
    /** The parent of the top-level categories. */
    const val ROOT_ID = "root-campfire"
  }
}

/** The id [BrowseTree.children] lists this category's contents under. */
val AndroidAutoCategory.browseId: String
  get() = when (this) {
    AndroidAutoCategory.Home -> HOME_ID
    AndroidAutoCategory.Shows -> SHOWS_ID
    AndroidAutoCategory.Series -> SERIES_ID
    AndroidAutoCategory.Authors -> AUTHORS_ID
    AndroidAutoCategory.Playlists -> PLAYLISTS_ID
    AndroidAutoCategory.Collections -> COLLECTIONS_ID
    AndroidAutoCategory.Downloads -> DOWNLOADS_ID
  }

private val MediaTypeTimeout = 3.seconds
private val LoadTimeout = 5.seconds

internal const val ROOT_ID = BrowseTree.ROOT_ID

internal const val HOME_ID = "home-campfire"
internal const val SHOWS_ID = "shows-campfire"
internal const val SERIES_ID = "series-campfire"
internal const val SERIES_PREFIX = "series_"
internal const val AUTHORS_ID = "authors-campfire"
internal const val AUTHORS_PREFIX = "authors_"
internal const val PLAYLISTS_ID = "playlists-campfire"
internal const val PLAYLISTS_PREFIX = "playlists_"
internal const val COLLECTIONS_ID = "collections-campfire"
internal const val COLLECTIONS_PREFIX = "collections_"
internal const val DOWNLOADS_ID = "downloads-campfire"
internal const val PODCAST_PREFIX = "podcast_"
