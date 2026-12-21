// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.network.reachability

import app.campfire.account.api.AbsToken
import app.campfire.account.api.LocalServerUrls
import app.campfire.core.model.UserId
import app.campfire.core.session.UserSession
import app.campfire.network.FakeAccountManager
import app.campfire.network.FakeUserSessionManager
import app.campfire.network.di.installUserAuth
import app.campfire.network.di.userBearerAuthProvider
import app.campfire.network.testUser
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Test
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json

class LocalServerRouteTest {

  private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

  private val sessions = FakeUserSessionManager(UserSession.LoggedIn(testUser))
  private val localUrls = FakeLocalServerUrls()
  private val monitor = FakeNetworkMonitor(initial = wifi(id = 1L))
  private val permission = FakeLocalNetworkPermission()
  private val time = FakeFatherTime()

  /** Every request the engine saw, probes included, as "METHOD url". */
  private val sent = mutableListOf<String>()

  /** Whether the local address is up: it answers, or can't be connected to at all. */
  private var localUp = true

  /** Status the server answers real requests with, by host. */
  private val statusByHost = mutableMapOf<String, HttpStatusCode>()

  private val engine = MockEngine { request ->
    sent += request.url.toString()
    if (request.url.host == LOCAL_HOST && !localUp) throw ConnectTimeoutException("connect timed out")
    answer(request)
  }

  private fun MockRequestHandleScope.answer(request: HttpRequestData) = when {
    request.url.encodedPath.endsWith("/ping") -> respond("""{"success":true}""", HttpStatusCode.OK, jsonHeaders)
    else -> respond("{}", statusByHost[request.url.host] ?: HttpStatusCode.OK, jsonHeaders)
  }

  private val probeClient = HttpClient(engine) {
    install(HttpTimeout)
  }

  private fun routeWith(probeClient: HttpClient) = LocalServerRoute(
    userSessionManager = sessions,
    localServerUrls = localUrls,
    networkMonitor = monitor,
    localNetworkPermission = permission,
    fatherTime = time,
    probeClient = probeClient,
  )

  private val route = routeWith(probeClient)

  private val client = HttpClient(engine) {
    install(HttpTimeout)
    install(localServerRoutePlugin(route))
  }

  private suspend fun get(url: String): HttpResponse = client.get(url)

  @Test
  fun `requests for the server go to its local address once it answers`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")

    get("https://abs.example.com/api/me")
    get("https://abs.example.com/api/libraries?limit=5")

    assertThat(sent).containsExactly(
      "http://$LOCAL_HOST:13378/ping",
      "http://$LOCAL_HOST:13378/api/me",
      "http://$LOCAL_HOST:13378/api/libraries?limit=5",
    )
  }

  @Test
  fun `without a local address nothing changes and nothing is probed`() = runTest {
    get("https://abs.example.com/api/me")

    assertThat(sent).containsExactly("https://abs.example.com/api/me")
  }

  @Test
  fun `other hosts are left alone`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")

    get("https://covers.example.org/cover.jpg")

    assertThat(sent).containsExactly("https://covers.example.org/cover.jpg")
  }

  @Test
  fun `a server under a sub-path keeps the rest of the path`() = runTest {
    sessions.current = UserSession.LoggedIn(testUser.copy(serverUrl = "https://example.com/abs/"))
    localUrls.set(testUser.id, "$LOCAL_HOST:13378")

    get("https://example.com/abs/api/items/li_1/cover")

    assertThat(sent).containsExactly(
      "http://$LOCAL_HOST:13378/ping",
      "http://$LOCAL_HOST:13378/api/items/li_1/cover",
    )
  }

  @Test
  fun `a local address that doesn't answer leaves requests on the sign-in address`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    localUp = false

    get("https://abs.example.com/api/me")
    get("https://abs.example.com/api/me")

    // Probed once on this connection, not before every request
    assertThat(sent).containsExactly(
      "http://$LOCAL_HOST:13378/ping",
      "https://abs.example.com/api/me",
      "https://abs.example.com/api/me",
    )
  }

  @Test
  fun `the local address is tried again after a while on the same network`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    localUp = false
    get("https://abs.example.com/api/me")

    localUp = true
    time.nowMillis += LocalServerRoute.RETRY_AFTER.inWholeMilliseconds
    sent.clear()
    get("https://abs.example.com/api/me")

    assertThat(sent).containsExactly(
      "http://$LOCAL_HOST:13378/ping",
      "http://$LOCAL_HOST:13378/api/me",
    )
  }

  @Test
  fun `a request that can't connect to the local address is sent to the sign-in address instead`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    get("https://abs.example.com/api/me")

    localUp = false
    sent.clear()
    val response = get("https://abs.example.com/api/me")
    get("https://abs.example.com/api/me")

    assertThat(response.status).isEqualTo(HttpStatusCode.OK)
    assertThat(sent).containsExactly(
      "http://$LOCAL_HOST:13378/api/me",
      "https://abs.example.com/api/me",
      "https://abs.example.com/api/me",
    )
  }

  @Test
  fun `joining another network asks the local address again`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    localUp = false
    get("https://abs.example.com/api/me")

    localUp = true
    monitor.snapshot.value = wifi(id = 2L)
    sent.clear()
    get("https://abs.example.com/api/me")

    assertThat(sent).containsExactly(
      "http://$LOCAL_HOST:13378/ping",
      "http://$LOCAL_HOST:13378/api/me",
    )
  }

  @Test
  fun `the local address isn't tried over mobile data`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    monitor.snapshot.value = cellular()

    get("https://abs.example.com/api/me")

    assertThat(sent).containsExactly("https://abs.example.com/api/me")
  }

  @Test
  fun `the local address is tried over mobile data through a VPN`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    monitor.snapshot.value = cellular(vpn = true)

    get("https://abs.example.com/api/me")

    assertThat(sent).containsExactly(
      "http://$LOCAL_HOST:13378/ping",
      "http://$LOCAL_HOST:13378/api/me",
    )
  }

  @Test
  fun `the local address isn't tried while local network access is blocked`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    permission.missing.value = true

    get("https://abs.example.com/api/me")

    assertThat(sent).containsExactly("https://abs.example.com/api/me")
  }

  @Test
  fun `something else answering on the local address doesn't count`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    val portal = MockEngine { request ->
      sent += request.url.toString()
      respond("<html>Sign in to the Wi-Fi</html>", HttpStatusCode.OK)
    }
    val portalRoute = routeWith(HttpClient(portal) { install(HttpTimeout) })

    assertThat(portalRoute.localUrlFor(Url("https://abs.example.com/api/me"))).isNull()
  }

  @Test
  fun `a socket url keeps a socket scheme`() {
    val rebased = Url("wss://abs.example.com/socket.io/?EIO=4").rebase("", Url("http://$LOCAL_HOST:13378"))

    assertThat(rebased.toString()).isEqualTo("ws://$LOCAL_HOST:13378/socket.io/?EIO=4")
  }

  @Test
  fun `a local address without a scheme is plain http`() {
    assertThat(parseLocalBase("$LOCAL_HOST:13378/")?.toString()).isEqualTo("http://$LOCAL_HOST:13378")
    assertThat(parseLocalBase("https://abs.lan")?.toString()).isEqualTo("https://abs.lan")
    assertThat(parseLocalBase("   ")).isNull()
  }

  @Test
  fun `a 401 from the local address refreshes the token and retries there`() = runTest {
    localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
    val accountManager = FakeAccountManager().apply { tokens[testUser.id] = AbsToken("expired", "refresh") }
    var meCalls = 0
    val authEngine = MockEngine { request ->
      sent += "${request.method.value} ${request.url} ${request.headers[HttpHeaders.Authorization]}"
      when {
        request.url.encodedPath == "/ping" -> respond("""{"success":true}""", HttpStatusCode.OK, jsonHeaders)
        request.url.encodedPath == "/auth/refresh" -> respond(
          """{"user":{"accessToken":"fresh","refreshToken":"refresh-2"}}""",
          HttpStatusCode.OK,
          jsonHeaders,
        )
        else -> {
          meCalls++
          val authorized = request.headers[HttpHeaders.Authorization] == "Bearer fresh"
          respond("{}", if (authorized) HttpStatusCode.OK else HttpStatusCode.Unauthorized, jsonHeaders)
        }
      }
    }
    val authRoute = routeWith(HttpClient(authEngine) { install(HttpTimeout) })
    val authClient = HttpClient(authEngine) {
      install(HttpTimeout)
      install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
      install(localServerRoutePlugin(authRoute))
      installUserAuth(userBearerAuthProvider(sessions, accountManager), sessions, authRoute)
    }

    val response = authClient.get("https://abs.example.com/api/me")

    assertThat(sent).containsExactly(
      "GET http://$LOCAL_HOST:13378/ping null",
      "GET http://$LOCAL_HOST:13378/api/me Bearer expired",
      "POST http://$LOCAL_HOST:13378/auth/refresh null",
      "GET http://$LOCAL_HOST:13378/api/me Bearer fresh",
    )
    assertThat(response.status).isEqualTo(HttpStatusCode.OK)
    assertThat(meCalls).isEqualTo(2)
    assertThat(accountManager.tokens[testUser.id]?.accessToken).isEqualTo("fresh")
  }

  @Test
  fun `the socket follows the route`() = runTest {
    route.observeBaseUrl(testUser.serverUrl).test {
      assertThat(awaitItem()).isEqualTo(testUser.serverUrl)

      localUrls.set(testUser.id, "http://$LOCAL_HOST:13378")
      assertThat(awaitItem()).isEqualTo("http://$LOCAL_HOST:13378")

      monitor.snapshot.value = cellular()
      assertThat(awaitItem()).isEqualTo(testUser.serverUrl)
    }
  }

  private class FakeLocalServerUrls : LocalServerUrls {
    private val urls = MutableStateFlow<Map<UserId, String>>(emptyMap())

    override suspend fun get(userId: UserId): String? = urls.value[userId]

    override suspend fun set(userId: UserId, url: String?) {
      urls.value = if (url.isNullOrBlank()) urls.value - userId else urls.value + (userId to url)
    }

    override fun observe(userId: UserId): Flow<String?> = urls.map { it[userId] }
  }

  private companion object {
    const val LOCAL_HOST = "192.168.1.10"
  }
}
