// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets.actions

import app.campfire.audioplayer.AudioPlayer
import app.campfire.audioplayer.AudioPlayerHolder
import app.campfire.audioplayer.PlaybackController
import app.campfire.core.di.ComponentHolder
import app.campfire.core.di.UserScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.sessions.api.SessionsRepository
import dev.zacsweers.metro.ContributesTo
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@ContributesTo(UserScope::class)
interface WidgetActionsComponent {
  val sessionsRepository: SessionsRepository
  val audioPlayerHolder: AudioPlayerHolder
  val playbackController: PlaybackController
}

/**
 * What a widget's buttons do. The system runs these in the app, starting it in the background
 * when it isn't running, so the first thing an action may have to do is wait for the signed-in
 * session to be restored.
 */
object WidgetActions {
  const val PLAY = "play"
  const val PAUSE = "pause"
  const val REWIND = "rewind"
  const val FORWARD = "forward"

  private val SESSION_TIMEOUT = 10.seconds
  private val SETTLE_TIMEOUT = 8.seconds

  // The snapshot publisher lets a change settle before writing it
  private val SNAPSHOT_TIME = 600.milliseconds

  /** Returns false when there was nothing to act on. */
  suspend fun perform(action: String): Boolean {
    val component = withTimeoutOrNull(SESSION_TIMEOUT) {
      ComponentHolder.subscribe<WidgetActionsComponent>().first()
    }
    if (component == null) {
      bark(LogPriority.WARN) { "Widget action '$action' dropped: nobody is signed in" }
      return false
    }

    // The player is main-thread bound
    return withContext(Dispatchers.Main) {
      val holder = component.audioPlayerHolder
      val player = holder.currentPlayer.value?.takeIf { it.preparedSession != null }
      when (action) {
        PLAY -> {
          val before = player?.state?.value
          when {
            // Nothing is loaded, as after the app was closed: pick up the book that was left
            player == null -> {
              val session = component.sessionsRepository.getCurrentSession() ?: return@withContext false
              component.playbackController.startSession(session.libraryItem.id, episodeId = session.episodeId)
            }
            before != AudioPlayer.State.Playing -> player.playPause()
          }
          holder.awaitSettled(before.takeIf { it != AudioPlayer.State.Playing })
          true
        }

        // With nothing loaded there is nothing to pause, and returning redraws a widget that
        // wrongly showed it playing
        PAUSE -> {
          val before = player?.state?.value
          player?.pause()
          if (before == AudioPlayer.State.Playing) holder.awaitSettled(before) else delay(SNAPSHOT_TIME)
          true
        }

        REWIND -> player?.seekBackward()?.also { delay(SNAPSHOT_TIME) } != null
        FORWARD -> player?.seekForward()?.also { delay(SNAPSHOT_TIME) } != null
        else -> false
      }
    }
  }

  /**
   * The system redraws the widgets when an action returns, so returning before playback has
   * actually started or stopped would redraw them as they were. Waits for the player to be
   * playing or paused, and no longer as it was [before], then for the snapshot to be written.
   */
  @OptIn(ExperimentalCoroutinesApi::class)
  private suspend fun AudioPlayerHolder.awaitSettled(before: AudioPlayer.State?) {
    withTimeoutOrNull(SETTLE_TIMEOUT) {
      currentPlayer
        .flatMapLatest { it?.state ?: flowOf(AudioPlayer.State.Disabled) }
        .first { it != before && (it == AudioPlayer.State.Playing || it == AudioPlayer.State.Paused) }
    }
    delay(SNAPSHOT_TIME)
  }
}
