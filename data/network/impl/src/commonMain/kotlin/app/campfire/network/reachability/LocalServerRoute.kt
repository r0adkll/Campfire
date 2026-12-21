// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.network.reachability

import app.campfire.account.api.LocalServerUrls
import app.campfire.account.api.UserSessionManager
import app.campfire.core.di.AppScope
import app.campfire.core.logging.Cork
import app.campfire.core.model.UserId
import app.campfire.core.permission.LocalNetworkPermissionController
import app.campfire.core.session.user
import app.campfire.core.time.FatherTime
import app.campfire.network.cleanServerUrl
import app.campfire.network.di.BaseClient
import app.campfire.network.di.isOnServer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import io.ktor.client.HttpClient
import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.URLParserException
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.isSecure
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Sends the session user's requests to their server's local address while it answers, so listening
 * at home doesn't go out through a reverse proxy on the internet and back in.
 *
 * Whether the local address answers is learned once per network connection, with a quick `/ping`
 * before the first request that would use it. A connection failure on the local address falls back to
 * the sign-in address for that request and marks the local address unavailable on this connection;
 * it's tried again after [RETRY_AFTER], or as soon as the device joins another network.
 *
 * It's never tried where it can't be reached: over mobile data alone (unless a VPN is up), or while
 * the OS blocks local network access.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<ServerRoute>())
@Inject
class LocalServerRoute(
  private val userSessionManager: UserSessionManager,
  private val localServerUrls: LocalServerUrls,
  private val networkMonitor: NetworkMonitor,
  private val localNetworkPermission: LocalNetworkPermissionController,
  private val fatherTime: FatherTime,
  @BaseClient private val probeClient: HttpClient,
) : ServerRoute, Cork {

  override val tag: String = "LocalServerRoute"
  override val enabled: Boolean = true

  private val verdict = MutableStateFlow<Verdict?>(null)
  private val probeLock = Mutex()

  /**
   * [url] moved onto the session user's local address, or null to send it where it was going: it's
   * not for their server, they have no local address, or the local address doesn't answer here.
   */
  internal suspend fun localUrlFor(url: Url): Url? {
    val user = userSessionManager.current.user ?: return null
    if (!url.isOnServer(user.serverUrl)) return null
    val local = localServerUrls.get(user.id)?.let(::parseLocalBase) ?: return null
    val server = parseServerBase(user.serverUrl) ?: return null

    val prefix = server.encodedPath.trimEnd('/')
    val path = url.encodedPath
    // A server under a sub-path (https://example.com/abs) only owns what's below it
    if (path != prefix && !path.startsWith("$prefix/") && prefix.isNotEmpty()) return null

    if (!isAvailable(user.id, local)) return null
    return url.rebase(prefix, local)
  }

  /** Records that a request to [localUrl] couldn't connect, so the next ones go to the sign-in address. */
  internal fun failed(localUrl: Url) {
    val origin = serverOrigin(localUrl)
    val current = verdict.value ?: return
    if (current.origin != origin || !current.available) return
    val unavailable = current.copy(available = false, checkedAtMs = fatherTime.nowInEpochMillis())
    if (verdict.compareAndSet(current, unavailable)) {
      ibark { "Local address stopped answering; using the sign-in address" }
    }
  }

  /**
   * Whether [url] is on the local address of [userId]'s server that requests currently go to. A
   * response from there is as much the user's own server as one from the sign-in address.
   */
  internal fun isActiveLocalAddress(userId: UserId, url: Url): Boolean {
    val current = verdict.value ?: return false
    return current.available &&
      current.userId == userId &&
      serverOrigin(url).equals(current.origin, ignoreCase = true)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  override fun observeBaseUrl(serverUrl: String): Flow<String> {
    val server = parseServerBase(serverUrl) ?: return flowOf(serverUrl)
    // Follows the session rather than reading it once: during sign-in the socket asks before the
    // new session is published
    return userSessionManager.observe()
      .map { session -> session.user?.takeIf { it.serverUrl == serverUrl }?.id }
      .distinctUntilChanged()
      .flatMapLatest { userId ->
        if (userId == null) return@flatMapLatest flowOf(serverUrl)
        combine(
          networkMonitor.snapshot.map { it.id to it.connected },
          localServerUrls.observe(userId),
          localNetworkPermission.observePermissionMissing(),
          verdict.map { it?.available },
        ) { _, local, _, _ -> local }
          .mapLatest { local ->
            if (local == null) return@mapLatest serverUrl
            localUrlFor(server)?.toString()?.trimEnd('/') ?: serverUrl
          }
      }
      .distinctUntilChanged()
  }

  private suspend fun isAvailable(userId: UserId, local: Url): Boolean {
    val network = networkMonitor.snapshot.value
    if (!canReach(local, network)) return false

    val origin = serverOrigin(local)
    knownAvailability(userId, origin, network)?.let { return it }

    // One probe per connection: everyone else waits for its answer rather than probing again
    return probeLock.withLock {
      knownAvailability(userId, origin, network)?.let { return@withLock it }
      val available = probe(local)
      verdict.value = Verdict(
        userId = userId,
        origin = origin,
        networkId = network.id,
        available = available,
        checkedAtMs = fatherTime.nowInEpochMillis(),
      )
      ibark { if (available) "Local address answers on this network" else "Local address doesn't answer here" }
      available
    }
  }

  /** What's known for [origin] on this connection, or null when it needs (re)checking. */
  private fun knownAvailability(userId: UserId, origin: String, network: NetworkSnapshot): Boolean? {
    val current = verdict.value ?: return null
    if (current.userId != userId || current.origin != origin || current.networkId != network.id) return null
    if (current.available) return true
    val retryDue = fatherTime.nowInEpochMillis() - current.checkedAtMs >= RETRY_AFTER.inWholeMilliseconds
    return if (retryDue) null else false
  }

  private fun canReach(local: Url, network: NetworkSnapshot): Boolean {
    if (!network.connected) return false
    return routeVerdict(
      locality = ServerLocality.ofHost(local.host),
      network = network,
      isSupported = networkMonitor.isSupported,
      // The sign-in address covers mobile data, so the local one is never worth trying there
      avoidMobileData = true,
      localNetworkBlocked = localNetworkPermission.isPermissionMissing(),
    ) == RouteVerdict.Allow
  }

  /**
   * Asks the local address for Audiobookshelf's `/ping`. Only a server answering like Audiobookshelf
   * counts, so a captive portal or another device that happens to have the address doesn't.
   */
  private suspend fun probe(local: Url): Boolean = try {
    val response = probeClient.get("${local.toString().trimEnd('/')}/ping") {
      timeout {
        connectTimeoutMillis = PROBE_TIMEOUT_MILLIS
        socketTimeoutMillis = PROBE_TIMEOUT_MILLIS
        requestTimeoutMillis = PROBE_TIMEOUT_MILLIS * 2
      }
      header(HttpHeaders.CacheControl, "no-store")
    }
    response.status.isSuccess() && response.bodyAsText().isAbsPong()
  } catch (e: CancellationException) {
    throw e
  } catch (e: Throwable) {
    dbark(e) { "Local address probe failed" }
    false
  }

  private data class Verdict(
    val userId: UserId,
    val origin: String,
    val networkId: Long,
    val available: Boolean,
    val checkedAtMs: Long,
  )

  companion object {
    /** How long a local address that didn't answer is left alone on the same connection. */
    val RETRY_AFTER = 5.minutes

    internal const val PROBE_TIMEOUT_MILLIS = 2_000L
  }
}

/**
 * Sends requests for the session user's server to its local address while that answers (see
 * [LocalServerRoute]).
 *
 * Install it inside the reachability gate, so that keeps judging the sign-in address, and before
 * [io.ktor.client.plugins.auth.Auth]: auth only answers a 401 from the host it sent the request to,
 * so it has to send it to the local address itself. Credentials are still decided for the sign-in
 * address, since they're added before any `Send` hook runs.
 *
 * A request that can't connect to the local address is sent again to the sign-in address. Nothing
 * reached the server, so that's safe for any request.
 */
internal fun localServerRoutePlugin(route: LocalServerRoute): ClientPlugin<Unit> =
  createClientPlugin("LocalServerRoute") {
    on(Send) { request ->
      val original = request.url.build()
      val local = route.localUrlFor(original) ?: return@on proceed(request)

      // Plugins further out hold this same builder, so it goes back to the sign-in address once the
      // local attempt is over, whichever way it ended
      request.url.takeFrom(local)
      try {
        proceed(request)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        if (!e.isConnectFailure()) throw e
        route.failed(local)
        request.url.takeFrom(original)
        proceed(request)
      } finally {
        request.url.takeFrom(original)
      }
    }
  }

/** The sign-in address, as the clients build request URLs from it. */
private fun parseServerBase(serverUrl: String): Url? = try {
  Url(cleanServerUrl(serverUrl))
} catch (e: URLParserException) {
  null
}

/** A local address; one typed without a scheme is plain http, as Audiobookshelf serves on a LAN. */
internal fun parseLocalBase(raw: String): Url? {
  val trimmed = raw.trim().trimEnd('/')
  if (trimmed.isEmpty()) return null
  val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
  return try {
    Url(withScheme).takeIf { it.host.isNotEmpty() }
  } catch (e: URLParserException) {
    null
  }
}

/** [this] with its server base ([prefix]) swapped for [base], keeping a socket's ws(s) scheme a socket's. */
internal fun Url.rebase(prefix: String, base: Url): Url = URLBuilder(this).apply {
  protocol = when (this@rebase.protocol.name) {
    URLProtocol.WS.name, URLProtocol.WSS.name -> if (base.protocol.isSecure()) URLProtocol.WSS else URLProtocol.WS
    else -> base.protocol
  }
  host = base.host
  port = base.specifiedPort
  val path = base.encodedPath.trimEnd('/') + this@rebase.encodedPath.removePrefix(prefix)
  encodedPathSegments = if (path.isEmpty()) emptyList() else path.split('/')
}.build()

private val pongJson = Json { ignoreUnknownKeys = true }

private fun String.isAbsPong(): Boolean = try {
  pongJson.parseToJsonElement(this).jsonObject["success"]?.jsonPrimitive?.booleanOrNull == true
} catch (e: IllegalArgumentException) {
  false
}
