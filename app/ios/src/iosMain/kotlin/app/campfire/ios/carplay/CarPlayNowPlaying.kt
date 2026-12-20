// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.carplay

import app.campfire.audioplayer.AudioPlayerHolder
import app.campfire.core.di.UserScope
import app.campfire.core.extensions.seconds
import app.campfire.core.model.Chapter
import app.campfire.core.model.Session
import app.campfire.sessions.api.SessionsRepository
import app.campfire.settings.api.PlaybackSettings
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import platform.CarPlay.CPInterfaceController
import platform.CarPlay.CPListItem
import platform.CarPlay.CPListSection
import platform.CarPlay.CPListTemplate
import platform.CarPlay.CPNowPlayingPlaybackRateButton
import platform.CarPlay.CPNowPlayingTemplate
import platform.CarPlay.CPNowPlayingTemplateObserverProtocol
import platform.darwin.NSObject

/**
 * The car's Now Playing screen. The system draws it from the Now Playing entry and the remote
 * commands the player already publishes (see `IosAudioPlayer`); this adds what an audiobook wants
 * on top: a speed button and the chapter list behind the Up Next button.
 */
@SingleIn(UserScope::class)
@Inject
class CarPlayNowPlaying(
  private val audioPlayerHolder: AudioPlayerHolder,
  private val playbackSettings: PlaybackSettings,
  private val sessionsRepository: SessionsRepository,
) {

  /** Configures the shared template and keeps it in step with what is playing until cancelled. */
  suspend fun attach(interfaceController: CPInterfaceController, chaptersTitle: String) {
    val template = CPNowPlayingTemplate.sharedTemplate
    val observer = UpNextObserver { showChapters(interfaceController, chaptersTitle) }

    template.updateNowPlayingButtons(
      listOf(CPNowPlayingPlaybackRateButton { _ -> cyclePlaybackSpeed() }),
    )
    template.setUpNextTitle(chaptersTitle)
    template.addObserver(observer)
    try {
      sessionsRepository.observeCurrentSession()
        .map { session -> session?.chapters.orEmpty().size > 1 }
        .distinctUntilChanged()
        .collect { hasChapters -> template.setUpNextButtonEnabled(hasChapters) }
    } finally {
      template.removeObserver(observer)
      template.setUpNextButtonEnabled(false)
    }
  }

  private fun cyclePlaybackSpeed() {
    val player = audioPlayerHolder.currentPlayer.value ?: return
    val rates = playbackSettings.playbackRates.ifEmpty { return }
    val currentIndex = rates.indexOfFirst { it == player.playbackSpeed.value }
    player.setPlaybackSpeed(rates[(currentIndex + 1) % rates.size])
  }

  private fun showChapters(interfaceController: CPInterfaceController, title: String) {
    val player = audioPlayerHolder.currentPlayer.value ?: return
    val session = player.preparedSession ?: return
    // CarPlay throws when an app stacks more templates than it allows an audio app
    if (interfaceController.templates.size >= MAX_TEMPLATE_DEPTH) return

    val current = session.chapterAt(player.overallTime.value)
    val items = session.chapters
      .take(CPListTemplate.maximumItemCount.toInt())
      .map { chapter ->
        CPListItem(text = chapter.title, detailText = chapter.duration.asClockTime()).apply {
          setPlaying(chapter.id == current?.id)
          setHandler { _, completion ->
            audioPlayerHolder.currentPlayer.value?.seekTo(chapter.start.seconds)
            completion?.invoke()
            interfaceController.popTemplateAnimated(true, completion = null)
          }
        }
      }

    interfaceController.pushTemplate(
      CPListTemplate(title = title, sections = listOf(CPListSection(items = items))),
      animated = true,
      completion = null,
    )
  }

  private class UpNextObserver(
    private val onUpNext: () -> Unit,
  ) : NSObject(), CPNowPlayingTemplateObserverProtocol {

    override fun nowPlayingTemplateUpNextButtonTapped(nowPlayingTemplate: CPNowPlayingTemplate) = onUpNext()
  }
}

/** The most templates CarPlay lets an audio app stack, the root included. */
internal const val MAX_TEMPLATE_DEPTH = 5

private val Session.chapters: List<Chapter>
  get() = episode?.chapters ?: libraryItem.media.chapters

private fun Duration.asClockTime(): String = toComponents { hours, minutes, seconds, _ ->
  val mm = minutes.toString().padStart(if (hours > 0) 2 else 1, '0')
  val ss = seconds.toString().padStart(2, '0')
  if (hours > 0) "$hours:$mm:$ss" else "$mm:$ss"
}
