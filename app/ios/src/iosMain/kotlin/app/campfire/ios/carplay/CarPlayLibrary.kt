// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.carplay

import app.campfire.audioplayer.AudioPlayer
import app.campfire.audioplayer.AudioPlayerHolder
import app.campfire.audioplayer.PlaybackController
import app.campfire.audioplayer.impl.browse.BrowseEntry
import app.campfire.audioplayer.impl.browse.BrowseTree
import app.campfire.core.di.UserScope
import app.campfire.core.logging.Cork
import app.campfire.core.model.Media
import app.campfire.core.model.Session
import app.campfire.core.session.UserSession
import app.campfire.sessions.api.SessionsRepository
import app.campfire.settings.api.AndroidAutoCategory
import campfire.app.ios.generated.resources.Res
import campfire.app.ios.generated.resources.carplay_book_count
import campfire.app.ios.generated.resources.carplay_category_authors
import campfire.app.ios.generated.resources.carplay_category_collections
import campfire.app.ios.generated.resources.carplay_category_downloads
import campfire.app.ios.generated.resources.carplay_category_home
import campfire.app.ios.generated.resources.carplay_category_more
import campfire.app.ios.generated.resources.carplay_category_playlists
import campfire.app.ios.generated.resources.carplay_category_series
import campfire.app.ios.generated.resources.carplay_category_shows
import campfire.app.ios.generated.resources.carplay_chapters
import campfire.app.ios.generated.resources.carplay_empty_title
import campfire.app.ios.generated.resources.carplay_episode_count
import campfire.app.ios.generated.resources.carplay_item_count
import campfire.app.ios.generated.resources.carplay_loading
import campfire.app.ios.generated.resources.carplay_signed_out_subtitle
import campfire.app.ios.generated.resources.carplay_signed_out_title
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import platform.CarPlay.CPInterfaceController
import platform.CarPlay.CPListItem
import platform.CarPlay.CPListItemAccessoryTypeDisclosureIndicator
import platform.CarPlay.CPListItemAccessoryTypeNone
import platform.CarPlay.CPListSection
import platform.CarPlay.CPListTemplate
import platform.CarPlay.CPNowPlayingTemplate
import platform.CarPlay.CPTabBarTemplate
import platform.CarPlay.CPTabBarTemplateDelegateProtocol
import platform.CarPlay.CPTemplate
import platform.UIKit.UIImage
import platform.darwin.NSObject

/**
 * The signed-in account's library on the car's screen: the [BrowseTree] Android Auto browses,
 * drawn with CarPlay's templates. Categories are tabs, folders push a list, and a book or episode
 * starts playing and opens Now Playing.
 */
@SingleIn(UserScope::class)
@Inject
class CarPlayLibrary(
  private val userSession: UserSession,
  private val browseTree: BrowseTree,
  private val playbackController: PlaybackController,
  private val audioPlayerHolder: AudioPlayerHolder,
  private val sessionsRepository: SessionsRepository,
  private val artwork: CarPlayArtwork,
  private val nowPlaying: CarPlayNowPlaying,
) {

  /** Takes over [interfaceController] and keeps what it shows current until cancelled. */
  suspend fun show(interfaceController: CPInterfaceController): Nothing = coroutineScope {
    if (userSession !is UserSession.LoggedIn) {
      interfaceController.setRootTemplate(signedOutTemplate(), animated = false, completion = null)
      awaitCancellation()
    }

    val connection = Connection(interfaceController, scope = this, text = Text.load())
    launch { nowPlaying.attach(interfaceController, connection.text.chapters) }
    launch { browseTree.invalidations.collect { connection.showRoot() } }
    launch { sessionsRepository.observeCurrentSession().collect { connection.onPlayingChanged(it) } }
    connection.showRoot()
    awaitCancellation()
  }

  private suspend fun signedOutTemplate() = CPListTemplate(title = null, sections = emptyList<CPListSection>()).apply {
    setEmptyViewTitleVariants(listOf(getString(Res.string.carplay_signed_out_title)))
    setEmptyViewSubtitleVariants(listOf(getString(Res.string.carplay_signed_out_subtitle)))
  }

  /** A playable row on a template that is still on screen or in the stack behind it. */
  private class Row(val entry: BrowseEntry.Item, val item: CPListItem)

  private inner class Connection(
    private val interfaceController: CPInterfaceController,
    private val scope: CoroutineScope,
    val text: Text,
  ) {
    private val rootMutex = Mutex()

    /** Everything loading for the current root; replaced along with it. */
    private var contentScope = newContentScope()

    private val rows = mutableMapOf<CPListTemplate, List<Row>>()
    private val loadedAt = mutableMapOf<CPListTemplate, TimeMark>()

    /** Rows of a tab the driver hasn't opened yet, which fetch their covers once they do. */
    private val awaitingArtwork = mutableMapOf<CPListTemplate, List<Pair<BrowseEntry, CPListItem>>>()
    private var playing: Session? = null

    // The tab bar holds its delegate weakly
    private val tabDelegate = TabDelegate { template ->
      // Coming back to a tab is how the driver refreshes it: Home's shelves move as they listen
      val loaded = loadedAt[template] ?: return@TabDelegate
      if (loaded.elapsedNow() > TabStaleAfter) {
        contentScope.launch { reload(template, onScreen = true) }
      } else {
        loadArtwork(template)
      }
    }

    private fun newContentScope(): CoroutineScope = scope + SupervisorJob(scope.coroutineContext.job)

    suspend fun showRoot() = rootMutex.withLock {
      contentScope.coroutineContext.job.cancel()
      contentScope = newContentScope()
      rows.clear()
      loadedAt.clear()
      awaitingArtwork.clear()

      val categories = browseTree.children(BrowseTree.ROOT_ID).filterIsInstance<BrowseEntry.Category>()

      // CarPlay caps the tabs; the categories that don't fit share a last "More" tab
      val maxTabs = CPTabBarTemplate.maximumTabCount.toInt().coerceAtLeast(1)
      val tabbed = if (categories.size > maxTabs) categories.take(maxTabs - 1) else categories
      val overflow = categories.drop(tabbed.size)

      val tabs = tabbed.map { entry ->
        listTemplate(title = text.title(entry.category), parentId = entry.id).apply {
          setTabTitle(text.title(entry.category))
          setTabImage(UIImage.systemImageNamed(entry.category.symbol))
        }
      }
      val more = overflow.takeIf { it.isNotEmpty() }?.let { moreTemplate(it) }

      val tabBar = CPTabBarTemplate(templates = tabs + listOfNotNull(more))
      tabBar.setDelegate(tabDelegate)
      interfaceController.setRootTemplate(tabBar, animated = false, completion = null)

      // Every tab lists its rows up front, but only the one on screen fetches covers: asking a
      // server for a few hundred images in one go is how a client gets itself rate limited
      tabs.forEachIndexed { index, tab -> contentScope.launch { reload(tab, onScreen = index == 0) } }
    }

    fun onPlayingChanged(session: Session?) {
      playing = session
      markPlaying()
    }

    private fun listTemplate(title: String, parentId: String) =
      CPListTemplate(title = title, sections = emptyList<CPListSection>()).apply {
        setUserInfo(parentId)
        setEmptyViewTitleVariants(listOf(text.loading))
      }

    private fun moreTemplate(categories: List<BrowseEntry.Category>): CPListTemplate {
      val items = categories.map { entry ->
        folderRow(entry, title = text.title(entry.category), detail = null, symbol = entry.category.symbol)
      }
      return CPListTemplate(title = text.more, sections = listOf(CPListSection(items = items))).apply {
        setTabTitle(text.more)
        setTabImage(UIImage.systemImageNamed("ellipsis"))
      }
    }

    private suspend fun reload(template: CPListTemplate, onScreen: Boolean) {
      val parentId = template.userInfo as? String ?: return
      val entries = try {
        browseTree.children(parentId)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        ebark(throwable = e) { "Unable to load $parentId" }
        emptyList()
      }

      val limited = entries.take(CPListTemplate.maximumItemCount.toInt())
      val built = limited.map { entry -> entry to rowFor(entry) }

      template.updateSections(built.inSections())
      template.setEmptyViewTitleVariants(listOf(text.empty))
      rows[template] = built.mapNotNull { (entry, item) -> (entry as? BrowseEntry.Item)?.let { Row(it, item) } }
      loadedAt[template] = TimeSource.Monotonic.markNow()
      markPlaying()

      awaitingArtwork[template] = built.take(ArtworkPerList)
      if (onScreen) loadArtwork(template)
    }

    private fun loadArtwork(template: CPListTemplate) {
      awaitingArtwork.remove(template)?.forEach { (entry, item) ->
        contentScope.launch { artwork.load(entry)?.let(item::setImage) }
      }
    }

    /** Rows that follow one another under the same heading, such as a home shelf, share a section. */
    private fun List<Pair<BrowseEntry, CPListItem>>.inSections(): List<CPListSection> {
      val groups = mutableListOf<Pair<String?, MutableList<CPListItem>>>()
      for ((entry, item) in this) {
        val last = groups.lastOrNull()
        if (last != null && last.first == entry.groupTitle) {
          last.second += item
        } else {
          groups += entry.groupTitle to mutableListOf(item)
        }
      }
      return groups
        .take(CPListTemplate.maximumSectionCount.toInt())
        .map { (header, items) -> CPListSection(items = items, header = header, sectionIndexTitle = null) }
    }

    private suspend fun rowFor(entry: BrowseEntry): CPListItem = when (entry) {
      is BrowseEntry.Item -> itemRow(entry)

      is BrowseEntry.SeriesFolder -> folderRow(
        entry = entry,
        title = entry.series.name,
        detail = entry.series.books?.size?.let { text.count(Res.plurals.carplay_book_count, it) },
        symbol = "square.stack",
      )

      is BrowseEntry.AuthorFolder -> folderRow(
        entry = entry,
        title = entry.author.name,
        detail = entry.author.numBooks?.let { text.count(Res.plurals.carplay_book_count, it) },
        symbol = "person.crop.circle",
      )

      is BrowseEntry.CollectionFolder -> folderRow(
        entry = entry,
        title = entry.collection.name,
        detail = text.count(Res.plurals.carplay_book_count, entry.collection.books.size),
        symbol = "square.stack",
      )

      is BrowseEntry.PlaylistFolder -> folderRow(
        entry = entry,
        title = entry.playlist.name,
        detail = text.count(Res.plurals.carplay_item_count, entry.playlist.items.size),
        symbol = "list.bullet.rectangle",
      )

      is BrowseEntry.Category ->
        folderRow(entry, title = text.title(entry.category), detail = null, symbol = entry.category.symbol)
    }

    private suspend fun itemRow(entry: BrowseEntry.Item): CPListItem {
      val metadata = entry.item.media.metadata
      val podcast = entry.item.media as? Media.Podcast
      val title = metadata.title.orEmpty()

      if (entry.isFolder) {
        return folderRow(
          entry = entry,
          title = title,
          detail = podcast?.numEpisodes?.takeIf { it > 0 }?.let { text.count(Res.plurals.carplay_episode_count, it) }
            ?: metadata.authorName,
          symbol = "mic",
        )
      }

      return CPListItem(
        text = entry.episode?.title ?: title,
        detailText = if (entry.episode != null) title else metadata.authorName,
        image = UIImage.systemImageNamed(if (podcast != null) "mic" else "book.closed"),
        accessoryImage = null,
        accessoryType = CPListItemAccessoryTypeNone,
      ).apply {
        // Episode progress lives with the episode, not the show's item
        if (entry.episode == null) {
          entry.item.userMediaProgress?.let { progress ->
            setPlaybackProgress(if (progress.isFinished) 1.0 else progress.progress.toDouble().coerceIn(0.0, 1.0))
          }
        }
        setHandler { _, completion -> play(entry, completion) }
      }
    }

    private fun folderRow(entry: BrowseEntry, title: String, detail: String?, symbol: String) = CPListItem(
      text = title,
      detailText = detail,
      image = UIImage.systemImageNamed(symbol),
      accessoryImage = null,
      accessoryType = CPListItemAccessoryTypeDisclosureIndicator,
    ).apply {
      setHandler { _, completion -> openFolder(title, entry.id, completion) }
    }

    /** CarPlay shows a spinner on the tapped row until [completion] runs. */
    private fun openFolder(title: String, parentId: String, completion: (() -> Unit)?) {
      contentScope.launch {
        try {
          // Leave room for Now Playing and its chapter list above the deepest folder
          if (interfaceController.templates.size > MAX_TEMPLATE_DEPTH - 2) return@launch
          val template = listTemplate(title, parentId)
          reload(template, onScreen = true)
          interfaceController.pushTemplate(template, animated = true, completion = null)
        } finally {
          completion?.invoke()
        }
      }
    }

    private fun play(entry: BrowseEntry.Item, completion: (() -> Unit)?) {
      contentScope.launch {
        try {
          val player = audioPlayerHolder.currentPlayer.value
          if (player?.preparedSession.isFor(entry)) {
            // Already in the player: picking it again resumes rather than starting over
            if (player?.state?.value == AudioPlayer.State.Paused) player.playPause()
          } else {
            playbackController.startSession(itemId = entry.item.id, episodeId = entry.episode?.id)
            withTimeoutOrNull(StartTimeout) {
              sessionsRepository.observeCurrentSession().first { it.isFor(entry) }
            }
          }
          showNowPlaying()
        } finally {
          completion?.invoke()
        }
      }
    }

    private fun showNowPlaying() {
      val template = CPNowPlayingTemplate.sharedTemplate
      when {
        interfaceController.topTemplate == template -> Unit
        template in interfaceController.templates ->
          interfaceController.popToTemplate(template, animated = true, completion = null)
        else -> interfaceController.pushTemplate(template, animated = true, completion = null)
      }
    }

    private fun markPlaying() {
      val live = interfaceController.templates +
        (interfaceController.rootTemplate as? CPTabBarTemplate)?.templates.orEmpty()
      rows.keys.retainAll { it in live }
      awaitingArtwork.keys.retainAll { it in live }
      loadedAt.keys.retainAll { it in live }

      val session = playing
      rows.values.forEach { templateRows ->
        templateRows.forEach { row -> row.item.setPlaying(session.isFor(row.entry)) }
      }
    }
  }

  private class TabDelegate(
    private val onSelect: (CPListTemplate) -> Unit,
  ) : NSObject(), CPTabBarTemplateDelegateProtocol {

    override fun tabBarTemplate(tabBarTemplate: CPTabBarTemplate, didSelectTemplate: CPTemplate) {
      (didSelectTemplate as? CPListTemplate)?.let(onSelect)
    }
  }

  private class Text(
    private val categories: Map<AndroidAutoCategory, String>,
    val more: String,
    val loading: String,
    val empty: String,
    val chapters: String,
  ) {
    fun title(category: AndroidAutoCategory): String = categories.getValue(category)

    suspend fun count(resource: PluralStringResource, count: Int): String = getPluralString(resource, count, count)

    companion object {
      suspend fun load() = Text(
        categories = AndroidAutoCategory.entries.associateWith { getString(it.title) },
        more = getString(Res.string.carplay_category_more),
        loading = getString(Res.string.carplay_loading),
        empty = getString(Res.string.carplay_empty_title),
        chapters = getString(Res.string.carplay_chapters),
      )
    }
  }

  private companion object : Cork {
    override val tag: String = "CarPlay"

    /** How long the row keeps its spinner while the player takes the item. */
    val StartTimeout = 8.seconds

    val TabStaleAfter = 30.seconds

    /** CarPlay never says which rows are on screen, so only the head of a long list gets covers. */
    const val ArtworkPerList = 40
  }
}

private fun Session?.isFor(entry: BrowseEntry.Item): Boolean =
  this != null && libraryItem.id == entry.item.id && episodeId == entry.episode?.id

private val AndroidAutoCategory.title: StringResource
  get() = when (this) {
    AndroidAutoCategory.Home -> Res.string.carplay_category_home
    AndroidAutoCategory.Shows -> Res.string.carplay_category_shows
    AndroidAutoCategory.Series -> Res.string.carplay_category_series
    AndroidAutoCategory.Authors -> Res.string.carplay_category_authors
    AndroidAutoCategory.Playlists -> Res.string.carplay_category_playlists
    AndroidAutoCategory.Collections -> Res.string.carplay_category_collections
    AndroidAutoCategory.Downloads -> Res.string.carplay_category_downloads
  }

/** SF Symbols, the ones the iPhone tab bar and sidebar use where a category has a twin there. */
private val AndroidAutoCategory.symbol: String
  get() = when (this) {
    AndroidAutoCategory.Home -> "house"
    AndroidAutoCategory.Shows -> "mic"
    AndroidAutoCategory.Series -> "square.stack"
    AndroidAutoCategory.Authors -> "person.2"
    AndroidAutoCategory.Playlists -> "list.bullet.rectangle"
    AndroidAutoCategory.Collections -> "books.vertical"
    AndroidAutoCategory.Downloads -> "arrow.down.circle"
  }
