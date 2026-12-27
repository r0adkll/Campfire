// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.network.di

import app.campfire.account.api.AccountManager
import app.campfire.account.api.UserSessionManager
import app.campfire.core.app.ApplicationInfo
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.core.model.UserId
import app.campfire.core.session.user
import app.campfire.core.session.userId
import app.campfire.network.RefreshResponse
import app.campfire.network.asBearerTokens
import app.campfire.network.cleanServerUrl
import app.campfire.network.plugins.RedirectHeaderGuard
import app.campfire.network.plugins.suspendingDefaultHeaders
import app.campfire.network.reachability.LocalServerRoute
import app.campfire.network.reachability.ReachabilityGate
import app.campfire.network.reachability.WorkOffline
import app.campfire.network.reachability.localServerRoutePlugin
import app.campfire.network.reachability.probeServer
import app.campfire.network.reachability.serverReachabilityPlugin
import app.campfire.network.reachability.workOfflinePlugin
import com.livewire.plugin.network.ktor.LivewireNetworkPlugin
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.url
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLParserException
import io.ktor.http.Url
import io.ktor.http.encodedPath
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.Json

private const val AUDIO_PLAYER_CONNECT_TIMEOUT_MILLIS = 8_000L
private const val AUDIO_PLAYER_SOCKET_TIMEOUT_MILLIS = 8_000L

private val RESPONSE_CODE_REGEX = "RESPONSE: (\\d+)".toRegex(RegexOption.MULTILINE)

internal val HttpHeaders.RefreshToken: String get() = "x-refresh-token"
internal val HttpHeaders.ReturnTokens: String get() = "x-return-tokens"
internal val HttpHeaders.ServerUrl: String get() = "X-Server-Url"

@ContributesTo(AppScope::class)
interface HttpClientModule {

  @BaseClient
  @SingleIn(AppScope::class)
  @Provides
  fun provideHttpClient(
    applicationInfo: ApplicationInfo,
  ): HttpClient {
    return HttpClient {
      // Debug-only network inspection. This installs a ResponseObserver that reads the full
      // body of every response, so it must never ride along on release builds.
      if (applicationInfo.debugBuild) {
        install(LivewireNetworkPlugin)
      }

      install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        requestTimeoutMillis = 30_000
        socketTimeoutMillis = 30_000
      }

      install(ContentNegotiation) {
        json(
          Json {
            isLenient = true
            ignoreUnknownKeys = true
          },
        )
      }

      install(HttpCache)

      install(RedirectHeaderGuard)

      install(Logging) {
        // Ktor logs the full request URL (user's private server host included) at INFO,
        // so this must stay NONE on anything that forwards logs to crash reporting.
        level = when {
          applicationInfo.debugBuild -> LogLevel.INFO
          else -> LogLevel.NONE
        }

        filter { builder ->
          // Ignore image requests
          val path = builder.url.encodedPath
          !path.endsWith("/cover") && !path.endsWith("/image")
        }

        logger = object : Logger {
          override fun log(message: String) {
            val responseCode = RESPONSE_CODE_REGEX.find(message)
              ?.groupValues?.getOrNull(1)?.toIntOrNull()
              ?: -1

            val priority = when (responseCode) {
              in 200 until 300 -> LogPriority.INFO
              in 300 until 400 -> LogPriority.WARN
              in 400 until 600 -> LogPriority.ERROR
              else -> LogPriority.DEBUG
            }

            bark(
              tag = "KtorClient",
              priority = priority,
            ) { message }
          }
        }

        sanitizeHeader { header ->
          if (applicationInfo.debugBuild) return@sanitizeHeader false
          header == HttpHeaders.Authorization ||
            header == HttpHeaders.Cookie ||
            header == HttpHeaders.SetCookie ||
            header == HttpHeaders.RefreshToken ||
            header == HttpHeaders.ServerUrl
        }
      }

      defaultRequest {
        header(
          HttpHeaders.UserAgent,
          applicationInfo.userAgent,
        )
      }
    }
  }

  /**
   * The one bearer provider for the current user, shared by every client that authenticates as
   * them. The provider owns the cached token and single-flights refreshes, so sharing the
   * instance (rather than installing `bearer {}` per client) keeps a single refresh authority.
   */
  @SingleIn(AppScope::class)
  @Provides
  fun provideUserBearerAuthProvider(
    userSessionManager: UserSessionManager,
    accountManager: AccountManager,
  ): BearerAuthProvider = userBearerAuthProvider(userSessionManager, accountManager)

  @DownloadClient
  @SingleIn(AppScope::class)
  @Provides
  fun provideDownloadHttpClient(
    applicationInfo: ApplicationInfo,
    workOffline: WorkOffline,
    localServerRoute: LocalServerRoute,
  ): HttpClient = HttpClient {
    configureDownloadHttpClient(applicationInfo, workOffline, localServerRoute)
  }

  @UserClient
  @SingleIn(AppScope::class)
  @Provides
  fun provideUserHttpClient(
    @BaseClient baseClient: HttpClient,
    userSessionManager: UserSessionManager,
    accountManager: AccountManager,
    bearerAuthProvider: BearerAuthProvider,
    reachabilityGate: ReachabilityGate,
    localServerRoute: LocalServerRoute,
  ): HttpClient = baseClient.config {
    configureUserHttpClient(userSessionManager, accountManager, bearerAuthProvider, reachabilityGate, localServerRoute)
  }

  @AudioPlayerClient
  @SingleIn(AppScope::class)
  @Provides
  fun provideAudioPlayerHttpClient(
    applicationInfo: ApplicationInfo,
    userSessionManager: UserSessionManager,
    accountManager: AccountManager,
    bearerAuthProvider: BearerAuthProvider,
    workOffline: WorkOffline,
    localServerRoute: LocalServerRoute,
  ): HttpClient = HttpClient {
    configureAudioPlayerClient(
      applicationInfo,
      userSessionManager,
      accountManager,
      bearerAuthProvider,
      workOffline,
      localServerRoute,
    )
  }
}

/**
 * Builds the [DownloadClient]: deliberately not derived from the base client, whose `HttpCache`
 * (and, in debug builds, Livewire inspection) reads whole responses into memory. There's no
 * request timeout, since a download legitimately takes minutes; the socket timeout instead
 * abandons a transfer that stops receiving data. Nothing goes out while the user is working offline.
 */
internal fun HttpClientConfig<*>.configureDownloadHttpClient(
  applicationInfo: ApplicationInfo,
  workOffline: WorkOffline,
  localServerRoute: LocalServerRoute? = null,
) {
  install(workOfflinePlugin(workOffline))

  install(HttpTimeout) {
    connectTimeoutMillis = 15_000
    socketTimeoutMillis = 60_000
  }

  install(RedirectHeaderGuard)

  defaultRequest {
    header(HttpHeaders.UserAgent, applicationInfo.userAgent)
  }

  localServerRoute?.let { install(localServerRoutePlugin(it)) }
}

/**
 * Configures the [UserClient] on top of the [BaseClient]'s config: authenticated as the session
 * user, with server reachability tracking and websocket support for the socket connection. Requests
 * for the user's server go to its local address while that answers.
 */
internal fun HttpClientConfig<*>.configureUserHttpClient(
  userSessionManager: UserSessionManager,
  accountManager: AccountManager,
  bearerAuthProvider: BearerAuthProvider,
  reachabilityGate: ReachabilityGate,
  localServerRoute: LocalServerRoute? = null,
) {
  install(serverReachabilityPlugin(reachabilityGate))

  install(WebSockets) {
    pingIntervalMillis = 20_000
  }

  // Inside the reachability gate, which judges the sign-in address, and outside auth, which only
  // answers a 401 from the host it sent the request to
  localServerRoute?.let { install(localServerRoutePlugin(it)) }

  installUserAuth(bearerAuthProvider, userSessionManager, localServerRoute)
  installUserExtraHeaders(userSessionManager, accountManager)
}

/**
 * Configures the [AudioPlayerClient]: like the [DownloadClient], it skips the base client's
 * `HttpCache` and debug inspection, which read whole responses into memory, and has no request
 * timeout so long streams aren't cut off. Its short connect and socket timeouts let a dead
 * connection fail over to the player's retry and cache handling quickly. `ContentNegotiation`
 * is installed because a 401 here runs the shared bearer provider's refresh on this client.
 * Nothing goes out while the user is working offline.
 */
internal fun HttpClientConfig<*>.configureAudioPlayerClient(
  applicationInfo: ApplicationInfo,
  userSessionManager: UserSessionManager,
  accountManager: AccountManager,
  bearerAuthProvider: BearerAuthProvider,
  workOffline: WorkOffline,
  localServerRoute: LocalServerRoute? = null,
) {
  install(workOfflinePlugin(workOffline))

  install(HttpTimeout) {
    connectTimeoutMillis = AUDIO_PLAYER_CONNECT_TIMEOUT_MILLIS
    socketTimeoutMillis = AUDIO_PLAYER_SOCKET_TIMEOUT_MILLIS
  }

  install(ContentNegotiation) {
    json(
      Json {
        isLenient = true
        ignoreUnknownKeys = true
      },
    )
  }

  install(RedirectHeaderGuard)

  defaultRequest {
    header(HttpHeaders.UserAgent, applicationInfo.userAgent)
  }

  // Outside auth, which only answers a 401 from the host it sent the request to
  localServerRoute?.let { install(localServerRoutePlugin(it)) }

  installUserAuth(bearerAuthProvider, userSessionManager, localServerRoute)
  installUserExtraHeaders(userSessionManager, accountManager)
}

/**
 * Applies the current session user's extra headers (e.g. reverse proxy auth) to requests for their
 * server. Requests can outlive the session that issued them (logout, account switch), so a request
 * made without a logged-in user goes out without extra headers rather than failing the pipeline.
 */
internal fun HttpClientConfig<*>.installUserExtraHeaders(
  userSessionManager: UserSessionManager,
  accountManager: AccountManager,
) {
  suspendingDefaultHeaders {
    val user = userSessionManager.current.user ?: return@suspendingDefaultHeaders
    if (!url.isOnServer(user.serverUrl)) return@suspendingDefaultHeaders
    accountManager.getExtraHeaders(user.id)?.forEach { (name, value) ->
      header(name, value)
    }
  }
}

/**
 * Installs bearer auth backed by [provider]. Every client authenticating as the session user must
 * install the same [userBearerAuthProvider] instance so they share its cached token and refresh.
 *
 * Only a 401 from the user's own server re-authorizes: Ktor retries a re-authorized request with
 * the token attached, so a 401 from any other host would otherwise receive it.
 */
internal fun HttpClientConfig<*>.installUserAuth(
  provider: BearerAuthProvider,
  userSessionManager: UserSessionManager,
  localServerRoute: LocalServerRoute? = null,
) {
  install(Auth) {
    providers += provider
    reAuthorizeOnResponse { response ->
      response.status == HttpStatusCode.Unauthorized &&
        userSessionManager.isUserServerUrl(response.request.url, localServerRoute)
    }
  }
}

/**
 * Whether [url] points at the session user's server. User credentials (the bearer token and the
 * account's extra headers) only ever go there: the user client also loads images from other
 * hosts, like book info provider covers and podcast feed artwork. With [localServerRoute], the
 * local address requests are currently routed to counts too: a 401 from there must refresh the token.
 */
internal fun UserSessionManager.isUserServerUrl(url: Url, localServerRoute: LocalServerRoute? = null): Boolean {
  val user = current.user ?: return false
  return url.isOnServer(user.serverUrl) || localServerRoute?.isActiveLocalAddress(user.id, url) == true
}

/**
 * Compares host and port only, so the socket's `ws(s)://` requests match an `http(s)://` server
 * URL. A server URL that doesn't parse matches nothing.
 */
internal fun Url.isOnServer(serverUrl: String): Boolean {
  val server = try {
    Url(cleanServerUrl(serverUrl))
  } catch (e: URLParserException) {
    return false
  }
  return host.equals(server.host, ignoreCase = true) && port == server.port
}

/**
 * Bearer auth for the current session's user. This is the ONLY place tokens are refreshed — the
 * provider caches the bearer pair and single-flights its own refresh, so refreshing anywhere else
 * would rotate the single-use refresh token underneath the cached copy and orphan it. Anything
 * outside the HTTP clients that needs a fresh token (e.g. the socket) must trigger this provider
 * via an authenticated request instead — see `UserClientTokenRefresher`.
 */
internal fun userBearerAuthProvider(
  userSessionManager: UserSessionManager,
  accountManager: AccountManager,
): BearerAuthProvider {
  val cachedFor = CachedTokenOwner()
  lateinit var provider: BearerAuthProvider
  provider = BearerAuthProvider(
    // Ktor sends the token with every request by default; only the user's server may receive it.
    sendWithoutRequestCallback = { request ->
      // The provider caches the bearer pair for as long as it lives, across sessions. This runs
      // ahead of every request, so drop the cached pair here once it belongs to someone else, or
      // the next account's requests would go out with the previous account's token.
      if (cachedFor.changedTo(userSessionManager.current.userId)) provider.clearToken()
      userSessionManager.isUserServerUrl(request.url.build())
    },
    loadTokens = {
      userSessionManager.current.userId?.let { userId ->
        accountManager.getToken(userId)?.asBearerTokens()
      }
    },
    refreshTokens = refreshTokens@{
      // Pin the user for the whole refresh: the session can end or switch while the refresh
      // request is in flight, and the rotated token belongs to the user it was issued for.
      val user = userSessionManager.current.user ?: return@refreshTokens null
      val sentAccessToken = response.request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")

      // Credential storage can refuse a read or a write (the iOS keychain while the device is
      // locked). The pair this provider holds is then the only usable copy: one it was sent but
      // couldn't store, or the stored one it can't read back right now.
      val heldTokens = oldTokens?.takeIf { it.accessToken == sentAccessToken }
      val tokens = try {
        accountManager.getToken(user.id)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        bark("KtorClient", LogPriority.ERROR, throwable = e) { "Unable to read the stored tokens" }
        // Without a refresh token to send, the server would reject the refresh and that would
        // sign the user out, so only go on with the pair held in memory.
        if (heldTokens == null) return@refreshTokens oldTokens
        null
      }
      val unstoredTokens = heldTokens?.takeIf { tokens?.accessToken != sentAccessToken }

      // Clients sharing this provider keep their own record of which requests predate a
      // refresh, so one can see a 401 for a token another has already rotated. Retry with the
      // stored token instead of spending its refresh token on a second rotation.
      if (
        unstoredTokens == null && tokens != null &&
        sentAccessToken != null && sentAccessToken != tokens.accessToken
      ) {
        return@refreshTokens tokens.asBearerTokens()
      }

      val refreshToken = if (unstoredTokens != null) unstoredTokens.refreshToken else tokens?.refreshToken
      val newTokenResponse = client.post {
        url("${cleanServerUrl(user.serverUrl)}/auth/refresh")
        refreshToken?.let {
          header(HttpHeaders.RefreshToken, it)
        }
        markAsRefreshTokenRequest()
        // A refresh only runs because the server just answered 401, and that answer hasn't reached
        // the reachability gate yet (it wraps this plugin), so a stale belief would skip this.
        probeServer()
      }

      return@refreshTokens if (newTokenResponse.status.isSuccess()) {
        val newToken = try {
          newTokenResponse.body<RefreshResponse>().asAbsToken()
        } catch (e: Exception) {
          bark("KtorClient", LogPriority.ERROR) { "Something went wrong trying to parse refresh token response" }
          return@refreshTokens null
        }
        if (newToken != null) {
          try {
            accountManager.updateToken(user.id, newToken)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            // The server has already rotated the pair, so the stored one is spent. Carry on with
            // the new pair in memory rather than dropping it: requests keep working for as long
            // as it lasts, where falling back to the stored pair would sign the user out.
            bark("KtorClient", LogPriority.ERROR, throwable = e) { "Unable to store the refreshed tokens" }
          }
          // The pair is stored for the user it was issued to. If the session moved to another
          // account meanwhile, don't hand it to the provider to cache for that account.
          newToken.asBearerTokens().takeIf { userSessionManager.current.userId == user.id }
        } else {
          bark("KtorClient", LogPriority.ERROR) { "No valid tokens in response, requiring authentication…" }
          accountManager.invalidateAccount(user)
          null
        }
      } else {
        bark("KtorClient", LogPriority.ERROR) { "[${newTokenResponse.status}] Refresh token request failed!" }
        // The server answers every refresh it rejects with a 401. Anything else, a 403 included,
        // comes from something in front of it (an access proxy, a firewall challenge) and says
        // nothing about the refresh token, so it must not sign the user out.
        if (newTokenResponse.status == HttpStatusCode.Unauthorized) {
          accountManager.invalidateAccount(user)
        }
        null
      }
    },
    realm = null,
    // The server rotates the single-use refresh token as soon as it handles the request. If the
    // request that triggered the refresh is cancelled after that (its screen closed), abandoning
    // the refresh would lose the new pair and leave a spent refresh token stored.
    nonCancellableRefresh = true,
  )
  return provider
}

/** Which user the bearer provider's cached token was loaded for. */
private class CachedTokenOwner {
  @Volatile
  private var userId: UserId? = null

  /** Records [current] as the owner, returning whether that is a change. */
  fun changedTo(current: UserId?): Boolean {
    if (current == userId) return false
    userId = current
    return true
  }
}
