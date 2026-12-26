// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.network

import app.campfire.account.api.AbsToken
import app.campfire.account.api.AccountManager
import app.campfire.account.api.UserSessionManager
import app.campfire.core.session.UserSession
import app.campfire.network.di.installUserAuth
import app.campfire.network.di.installUserExtraHeaders
import app.campfire.network.di.userBearerAuthProvider
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.Test
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json

/**
 * Requests on the user client can outlive the session that issued them, so the user-scoped
 * plugins must tolerate a missing or changing session instead of failing the request pipeline.
 */
class UserClientSessionTest {

  private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

  private fun client(
    engine: MockEngine,
    accountManager: AccountManager,
    sessionManager: UserSessionManager,
  ) = HttpClient(engine) {
    install(ContentNegotiation) {
      json(Json { ignoreUnknownKeys = true })
    }
    installUserAuth(userBearerAuthProvider(sessionManager, accountManager), sessionManager)
    installUserExtraHeaders(sessionManager, accountManager)
  }

  @Test
  fun extraHeadersAreAppliedForLoggedInUser() = runTest {
    val accountManager = FakeAccountManager().apply {
      tokens[testUser.id] = AbsToken("access", "refresh")
      extraHeaders = mapOf("X-Proxy-Auth" to "secret")
    }
    val sessionManager = FakeUserSessionManager(UserSession.LoggedIn(testUser))
    val proxyHeaders = mutableListOf<String?>()
    val engine = MockEngine { request ->
      proxyHeaders += request.headers["X-Proxy-Auth"]
      respond("{}", HttpStatusCode.OK, jsonHeaders)
    }

    client(engine, accountManager, sessionManager).get("https://abs.example.com/api/me")

    assertThat(proxyHeaders).containsExactly("secret")
  }

  @Test
  fun switchingAccountsOnTheSameServerSwitchesTheToken() = runTest {
    val other = testUser.copy(id = "other-user")
    val accountManager = FakeAccountManager().apply {
      tokens[testUser.id] = AbsToken("access-first", "refresh-first")
      tokens[other.id] = AbsToken("access-other", "refresh-other")
    }
    val sessionManager = FakeUserSessionManager(UserSession.LoggedIn(testUser))
    val authorizations = mutableListOf<String?>()
    val engine = MockEngine { request ->
      authorizations += request.headers[HttpHeaders.Authorization]
      respond("{}", HttpStatusCode.OK, jsonHeaders)
    }
    val client = client(engine, accountManager, sessionManager)

    client.get("https://abs.example.com/api/me")
    sessionManager.current = UserSession.LoggedIn(other)
    client.get("https://abs.example.com/api/me")

    assertThat(authorizations).containsExactly("Bearer access-first", "Bearer access-other")
  }

  @Test
  fun requestWithoutUserIsSentWithoutExtraHeaders() = runTest {
    val accountManager = FakeAccountManager().apply {
      extraHeaders = mapOf("X-Proxy-Auth" to "secret")
    }
    val sessionManager = FakeUserSessionManager(UserSession.LoggedOut)
    val proxyHeaders = mutableListOf<String?>()
    val engine = MockEngine { request ->
      proxyHeaders += request.headers["X-Proxy-Auth"]
      respond("{}", HttpStatusCode.OK, jsonHeaders)
    }

    val response = client(engine, accountManager, sessionManager).get("https://abs.example.com/api/me")

    assertThat(response.status).isEqualTo(HttpStatusCode.OK)
    assertThat(proxyHeaders).containsExactly(null)
  }

  @Test
  fun unauthorizedResponseWithoutUserSkipsRefresh() = runTest {
    val accountManager = FakeAccountManager()
    val sessionManager = FakeUserSessionManager(UserSession.LoggedIn(testUser))
    val engine = MockEngine { request ->
      when (request.url.encodedPath) {
        "/api/me" -> {
          // The session ends while the request is in flight.
          sessionManager.current = UserSession.LoggedOut
          respond("""{"error":"Unauthorized"}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        else -> error("No refresh expected without a logged-in user: ${request.url}")
      }
    }

    val response = client(engine, accountManager, sessionManager).get("https://abs.example.com/api/me")

    assertThat(response.status).isEqualTo(HttpStatusCode.Unauthorized)
    assertThat(accountManager.invalidatedUser).isNull()
  }

  @Test
  fun refreshedTokenIsStoredForTheUserThatRequestedIt() = runTest {
    val otherUser = testUser.copy(id = "user-2")
    val accountManager = FakeAccountManager().apply {
      tokens[testUser.id] = AbsToken("access-old", "refresh-old")
    }
    val sessionManager = FakeUserSessionManager(UserSession.LoggedIn(testUser))
    val engine = MockEngine { request ->
      when (request.url.encodedPath) {
        "/api/me" -> if (request.headers[HttpHeaders.Authorization] == "Bearer access-new") {
          respond("{}", HttpStatusCode.OK, jsonHeaders)
        } else {
          respond("""{"error":"Unauthorized"}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        "/auth/refresh" -> {
          // The user switches accounts while the refresh is in flight.
          sessionManager.current = UserSession.LoggedIn(otherUser)
          respond(
            """{"user":{"accessToken":"access-new","refreshToken":"refresh-new"}}""",
            HttpStatusCode.OK,
            jsonHeaders,
          )
        }
        else -> error("Unexpected request: ${request.url}")
      }
    }

    client(engine, accountManager, sessionManager).get("https://abs.example.com/api/me")

    assertThat(accountManager.tokens[testUser.id]).isEqualTo(AbsToken("access-new", "refresh-new"))
    assertThat(accountManager.tokens[otherUser.id]).isNull()
  }

  @Test
  fun refreshRejectedBySomethingInFrontOfTheServerKeepsTheUserSignedIn() = runTest {
    val accountManager = FakeAccountManager().apply {
      tokens[testUser.id] = AbsToken("access-old", "refresh-old")
    }
    val sessionManager = FakeUserSessionManager(UserSession.LoggedIn(testUser))
    val engine = MockEngine { request ->
      when (request.url.encodedPath) {
        "/api/me" -> respond("""{"error":"Unauthorized"}""", HttpStatusCode.Unauthorized, jsonHeaders)
        // An access proxy or firewall challenge, not the server's verdict on the refresh token.
        "/auth/refresh" -> respond("<html>Forbidden</html>", HttpStatusCode.Forbidden)
        else -> error("Unexpected request: ${request.url}")
      }
    }

    client(engine, accountManager, sessionManager).get("https://abs.example.com/api/me")

    assertThat(accountManager.invalidatedUser).isNull()
    assertThat(accountManager.tokens[testUser.id]).isEqualTo(AbsToken("access-old", "refresh-old"))
  }

  @Test
  fun refreshedTokensThatCannotBeStoredKeepTheUserSignedIn() = runTest {
    val accountManager = FakeAccountManager().apply {
      tokens[testUser.id] = AbsToken("access-1", "refresh-1")
    }
    val sessionManager = FakeUserSessionManager(UserSession.LoggedIn(testUser))
    // The server only accepts the newest pair, and each refresh token works once.
    var current = 1
    var accessExpired = false
    val engine = MockEngine { request ->
      when (request.url.encodedPath) {
        "/api/me" -> if (!accessExpired && request.headers[HttpHeaders.Authorization] == "Bearer access-$current") {
          respond("{}", HttpStatusCode.OK, jsonHeaders)
        } else {
          respond("""{"error":"Unauthorized"}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        "/auth/refresh" -> if (request.headers["x-refresh-token"] == "refresh-$current") {
          current++
          accessExpired = false
          respond(
            """{"user":{"accessToken":"access-$current","refreshToken":"refresh-$current"}}""",
            HttpStatusCode.OK,
            jsonHeaders,
          )
        } else {
          respond("""{"error":"Invalid refresh token"}""", HttpStatusCode.Unauthorized, jsonHeaders)
        }
        else -> error("Unexpected request: ${request.url}")
      }
    }
    val client = client(engine, accountManager, sessionManager)
    assertThat(client.get("https://abs.example.com/api/me").status).isEqualTo(HttpStatusCode.OK)

    // The device locks: the first token expires and its replacement can't be stored.
    accountManager.storageFailure = IllegalStateException("Keychain error -25308")
    accessExpired = true
    val whileLocked = client.get("https://abs.example.com/api/me")
    // Then that one expires too, with only the copy in memory to refresh from.
    accessExpired = true
    val stillLocked = client.get("https://abs.example.com/api/me")

    assertThat(whileLocked.status).isEqualTo(HttpStatusCode.OK)
    assertThat(stillLocked.status).isEqualTo(HttpStatusCode.OK)
    assertThat(accountManager.invalidatedUser).isNull()

    // Unlocked again, the next refresh stores the pair.
    accountManager.storageFailure = null
    accessExpired = true
    assertThat(client.get("https://abs.example.com/api/me").status).isEqualTo(HttpStatusCode.OK)
    assertThat(accountManager.tokens[testUser.id]).isEqualTo(AbsToken("access-4", "refresh-4"))
  }
}
