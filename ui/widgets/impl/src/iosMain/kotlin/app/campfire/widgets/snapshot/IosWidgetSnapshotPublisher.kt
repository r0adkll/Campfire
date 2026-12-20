// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets.snapshot

import app.campfire.audioplayer.AudioPlayer
import app.campfire.audioplayer.AudioPlayerHolder
import app.campfire.core.coroutines.CoroutineScopeHolder
import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.di.Scoped
import app.campfire.core.di.UserScope
import app.campfire.core.di.qualifier.ForScope
import app.campfire.core.image.CoverUrls
import app.campfire.core.logging.Corked
import app.campfire.core.logging.LogPriority
import app.campfire.core.model.Session
import app.campfire.core.time.FatherTime
import app.campfire.network.di.UserClient
import app.campfire.sessions.api.SessionsRepository
import app.campfire.settings.api.PlaybackSettings
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Keeps the widgets' snapshot in step with the player, for as long as someone is signed in.
 *
 * The widgets count a playing position up themselves, so a snapshot is only written when
 * something they can't work out changes: what is playing, whether it is, its speed, a seek or a
 * new chapter. Signing out leaves a signed-out snapshot behind.
 */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@ContributesIntoSet(UserScope::class, binding = binding<Scoped>())
@Inject
class IosWidgetSnapshotPublisher(
  private val sessionsRepository: SessionsRepository,
  private val audioPlayerHolder: AudioPlayerHolder,
  private val playbackSettings: PlaybackSettings,
  private val widgetTimelines: WidgetTimelines,
  private val fatherTime: FatherTime,
  private val dispatcherProvider: DispatcherProvider,
  @UserClient private val httpClient: HttpClient,
  @ForScope(UserScope::class) private val coroutineScopeHolder: CoroutineScopeHolder,
) : Scoped {

  override suspend fun onCreate() {
    if (!WidgetStore.isAvailable) return
    coroutineScopeHolder.get().launch {
      combine(
        sessionsRepository.observeCurrentSession(),
        audioPlayerHolder.currentPlayer.flatMapLatest { it?.observeLive() ?: flowOf(null) },
        playbackSettings.observeBackwardTimeMs(),
        playbackSettings.observeForwardTimeMs(),
      ) { session, live, backwardMs, forwardMs ->
        session?.let { Playing(it.toNowPlaying(live, backwardMs, forwardMs), it.libraryItem.media.coverImageUrl) }
      }
        // The session is rebuilt every few seconds while it plays, to no difference here
        .distinctUntilChanged()
        // One write for a change that arrives in pieces: a new chapter is a new title, duration and
        // position. Loading mostly passes in a moment, on the way to playing, and isn't worth a redraw.
        .debounce { if (it?.nowPlaying?.status == WidgetPlaybackStatus.Loading) LOADING_SETTLE_TIME else SETTLE_TIME }
        .collectLatest { publish(it) }
    }
  }

  override suspend fun onDestroy() {
    if (!WidgetStore.isAvailable) return
    withContext(dispatcherProvider.io) {
      WidgetStore.writeSnapshot(WidgetSnapshot(signedIn = false))
      WidgetStore.pruneCovers(keep = emptySet())
    }
    widgetTimelines.reload()
  }

  private suspend fun publish(playing: Playing?) {
    withContext(dispatcherProvider.io) {
      val nowPlaying = playing?.nowPlaying
      val cover = nowPlaying?.coverFile?.takeIf { ensureCover(it, playing.coverUrl) }
      WidgetStore.writeSnapshot(WidgetSnapshot(signedIn = true, nowPlaying = nowPlaying?.copy(coverFile = cover)))
      WidgetStore.pruneCovers(keep = setOfNotNull(cover))
    }
    widgetTimelines.reload()
  }

  /** Whether the cover is there to show, fetching it the first time an item is seen. */
  private suspend fun ensureCover(name: String, url: String): Boolean {
    if (name == fetchedCover?.first && url == fetchedCover?.second && WidgetStore.hasFile(name)) return true
    // Covers are decoration, and the server may be out of reach: an older copy will do
    val fetched = try {
      val response = httpClient.get(CoverUrls.sized(url, COVER_WIDTH))
      response.status.isSuccess() && WidgetStore.writeCover(name, response.bodyAsBytes())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      bark(LogPriority.WARN, throwable = e) { "Unable to load the widget's cover" }
      false
    }
    if (fetched) fetchedCover = name to url
    return fetched || WidgetStore.hasFile(name)
  }

  private var fetchedCover: Pair<String, String>? = null

  /**
   * The player's side of the snapshot. Emits when the widgets need telling, which leaves out the
   * position's ordinary ticking; each emission carries the position at that moment.
   */
  private fun AudioPlayer.observeLive(): Flow<Live?> = combine(
    state,
    currentMetadata,
    currentDuration,
    playbackSpeed,
    observeJumps(),
  ) { state, metadata, duration, speed, _ ->
    Live(
      title = metadata.title,
      status = when (state) {
        AudioPlayer.State.Playing -> WidgetPlaybackStatus.Playing
        AudioPlayer.State.Initializing, AudioPlayer.State.Buffering -> WidgetPlaybackStatus.Loading
        AudioPlayer.State.Paused, AudioPlayer.State.Disabled, AudioPlayer.State.Finished -> WidgetPlaybackStatus.Paused
      },
      position = currentTime.value,
      duration = duration.takeIf { it.isFinite() } ?: Duration.ZERO,
      overallTime = overallTime.value,
      speed = speed,
      atMillis = fatherTime.nowInEpochMillis(),
    )
  }

  /** Counts the times the position moved other than by playing. */
  private fun AudioPlayer.observeJumps(): Flow<Int> = flow {
    val drift = PlaybackDrift()
    var jumps = 0
    emit(jumps)
    currentTime.collect { position ->
      val playing = state.value == AudioPlayer.State.Playing
      if (drift.jumped(position, fatherTime.nowInEpochMillis(), playing, playbackSpeed.value)) emit(++jumps)
    }
  }

  private fun Session.toNowPlaying(live: Live?, backwardMs: Long, forwardMs: Long): WidgetNowPlaying {
    val metadata = libraryItem.media.metadata
    val overallTime = live?.overallTime ?: currentTime
    return WidgetNowPlaying(
      itemId = libraryItem.id,
      title = live?.title ?: title,
      bookTitle = metadata.title.orEmpty(),
      author = metadata.authorName ?: metadata.author,
      coverFile = WidgetStore.coverFileName(libraryItem.id),
      // Not in the player yet: this is where it was left, and playing picks it up from there
      status = live?.status ?: WidgetPlaybackStatus.Paused,
      position = live?.position ?: (currentTime - (chapter?.start?.toDouble()?.seconds ?: Duration.ZERO)),
      duration = live?.duration ?: currentDuration,
      speed = live?.speed ?: 1f,
      anchorEpochMillis = live?.atMillis ?: 0L,
      bookProgress = if (duration > Duration.ZERO) (overallTime / duration).toFloat().coerceIn(0f, 1f) else 0f,
      rewindSeconds = (backwardMs / 1000).toInt(),
      forwardSeconds = (forwardMs / 1000).toInt(),
    )
  }

  private data class Live(
    val title: String?,
    val status: WidgetPlaybackStatus,
    val position: Duration,
    val duration: Duration,
    val overallTime: Duration,
    val speed: Float,
    val atMillis: Long,
  )

  private data class Playing(
    val nowPlaying: WidgetNowPlaying,
    val coverUrl: String,
  )

  private companion object : Corked("WidgetSnapshot") {
    val SETTLE_TIME = 250.milliseconds
    val LOADING_SETTLE_TIME = 1500.milliseconds

    // Enough for the largest widget at 3x, and small enough for a widget to decode
    const val COVER_WIDTH = 480
  }
}
