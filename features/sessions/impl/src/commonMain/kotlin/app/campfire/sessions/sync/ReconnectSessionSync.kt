// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.sessions.sync

import app.campfire.core.coroutines.CoroutineScopeHolder
import app.campfire.core.di.Scoped
import app.campfire.core.di.UserScope
import app.campfire.core.di.qualifier.ForScope
import app.campfire.core.logging.Corked
import app.campfire.core.session.UserSession
import app.campfire.core.session.user
import app.campfire.network.reachability.ServerReachability
import app.campfire.network.reachability.reconnectTriggers
import dev.jordond.connectivity.Connectivity
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Uploads listening recorded while the server was out of reach as soon as it can be reached
 * again, and whatever an earlier session left behind as soon as this one starts, instead of
 * waiting for the next play or pause (the only other times sync runs).
 *
 * Reachability alone isn't enough to trigger on: it only changes when something makes a request,
 * and with the app in the background nothing does. So regaining the network, or moving back onto
 * a network that can reach a local server, triggers an attempt too. An attempt costs nothing while
 * the server still can't be reached (the request fails without touching the network) or when there
 * are no sessions to report. An open locally-owned session is re-sent whole on every sync, as the
 * periodic and pause syncs already do — the server upserts it by id, so a repeat is one idempotent
 * request per reconnect.
 */
@ContributesIntoSet(UserScope::class, binding = binding<Scoped>())
@Inject
class ReconnectSessionSync(
  private val userSession: UserSession,
  private val serverReachability: ServerReachability,
  private val connectivity: Connectivity,
  private val remoteSessionsUpdater: RemoteSessionsUpdater,
  @ForScope(UserScope::class) private val coroutineScopeHolder: CoroutineScopeHolder,
) : Scoped {

  companion object : Corked("ReconnectSessionSync")

  override suspend fun onCreate() {
    val serverUrl = userSession.user?.serverUrl ?: return
    coroutineScopeHolder.get().launch {
      // Listening can also be left over from a session that ended before it was uploaded: the
      // app was closed while the server was away, or the user was signed out and is back.
      ibark { "Session started; syncing sessions left from the last one" }
      sync()

      reconnectTriggers(
        status = serverReachability.status,
        inRange = serverReachability.observeInRange(serverUrl),
        online = connectivity.statusUpdates.map { it.isConnected },
      ).collect {
        ibark { "Server may be reachable again; syncing sessions recorded while away" }
        sync()
      }
    }
  }

  private suspend fun sync() {
    try {
      remoteSessionsUpdater.update(skipInterval = true)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      ebark(e) { "Session sync failed" }
    }
  }
}
