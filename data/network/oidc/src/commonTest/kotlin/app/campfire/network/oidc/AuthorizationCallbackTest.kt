// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.network.oidc

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.prop
import io.ktor.http.Url
import kotlin.test.Test

class AuthorizationCallbackTest {

  private val expectedState = "generated-state"
  private val verifier = "code-verifier"

  @Test
  fun `valid callback returns the generated state`() {
    val result = validateAuthorizationCallback(
      responseUrl = Url("campfireaudiobooks://oauth?code=abc123&state=$expectedState"),
      expectedState = expectedState,
      codeVerifier = verifier,
    )

    assertThat(result.getOrNull()).isEqualTo(OpenIdAuthorization(verifier, "abc123", expectedState))
  }

  @Test
  fun `trailing slash on redirect is accepted`() {
    val result = validateAuthorizationCallback(
      responseUrl = Url("campfireaudiobooks://oauth/?code=abc&state=$expectedState"),
      expectedState = expectedState,
      codeVerifier = verifier,
    )

    assertThat(result.getOrNull()).isEqualTo(OpenIdAuthorization(verifier, "abc", expectedState))
  }

  @Test
  fun `missing or mismatched state is rejected`() {
    val missing = validateAuthorizationCallback(
      responseUrl = Url("campfireaudiobooks://oauth?code=abc"),
      expectedState = expectedState,
      codeVerifier = verifier,
    ).exceptionOrNull()
    val mismatched = validateAuthorizationCallback(
      responseUrl = Url("campfireaudiobooks://oauth?code=abc&state=other-state"),
      expectedState = expectedState,
      codeVerifier = verifier,
    ).exceptionOrNull()

    assertThat(missing).isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
    assertThat(mismatched).isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
  }

  @Test
  fun `missing or blank code is rejected`() {
    val missing = validateAuthorizationCallback(
      responseUrl = Url("campfireaudiobooks://oauth?state=$expectedState"),
      expectedState = expectedState,
      codeVerifier = verifier,
    ).exceptionOrNull()
    val blank = validateAuthorizationCallback(
      responseUrl = Url("campfireaudiobooks://oauth?code=&state=$expectedState"),
      expectedState = expectedState,
      codeVerifier = verifier,
    ).exceptionOrNull()

    assertThat(missing).isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
    assertThat(blank).isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
  }

  @Test
  fun `callbacks outside the registered redirect are rejected`() {
    val callbacks = listOf(
      "http://oauth?code=abc&state=$expectedState",
      "campfireaudiobooks://oauth.evil.example?code=abc&state=$expectedState",
      "campfireaudiobooks://oauth/extra?code=abc&state=$expectedState",
      "campfireaudiobooks://user@oauth?code=abc&state=$expectedState",
      "campfireaudiobooks://oauth:1234?code=abc&state=$expectedState",
      "campfireaudiobooks://oauth?code=abc&state=$expectedState#fragment",
    )

    callbacks.forEach { callback ->
      val error = validateAuthorizationCallback(
        responseUrl = Url(callback),
        expectedState = expectedState,
        codeVerifier = verifier,
      ).exceptionOrNull()

      assertThat(error, "callback: $callback").isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
    }
  }

  @Test
  fun `callback using server mobile-redirect is rejected`() {
    val error = validateAuthorizationCallback(
      responseUrl = Url("https://abs.example.com/auth/openid/mobile-redirect?code=abc&state=$expectedState"),
      expectedState = expectedState,
      codeVerifier = verifier,
    ).exceptionOrNull()

    assertThat(error).isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
  }

  @Test
  fun `undefined code is treated as missing`() {
    val error = validateAuthorizationCallback(
      responseUrl = Url("campfireaudiobooks://oauth?code=undefined&state=$expectedState"),
      expectedState = expectedState,
      codeVerifier = verifier,
    ).exceptionOrNull()

    assertThat(error).isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
  }

  @Test
  fun `error and null callbacks become auth failures`() {
    val error = validateAuthorizationCallback(
      responseUrl = Url("campfireaudiobooks://oauth?error=access_denied&state=$expectedState"),
      expectedState = expectedState,
      codeVerifier = verifier,
    ).exceptionOrNull()
    val missing = validateAuthorizationCallback(
      responseUrl = null,
      expectedState = expectedState,
      codeVerifier = verifier,
    ).exceptionOrNull()

    assertThat(error).isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
      .prop(Throwable::message).isEqualTo("access_denied")
    assertThat(missing).isNotNull().isInstanceOf<OpenIdException.AuthFailure>()
  }

  @Test
  fun `redirect uri recognition allows case and trailing slash only`() {
    assertThat(isOAuthRedirectUri("campfireaudiobooks://oauth")).isEqualTo(true)
    assertThat(isOAuthRedirectUri("CAMPFIREAUDIOBOOKS://OAUTH/")).isEqualTo(true)
    assertThat(isOAuthRedirectUri("campfireaudiobooks://oauth.evil.example")).isEqualTo(false)
    assertThat(isOAuthRedirectUri("campfireaudiobooks://oauth/extra")).isEqualTo(false)
    assertThat(isOAuthRedirectUri("https://oauth")).isEqualTo(false)
    assertThat(isOAuthRedirectUri("not a url")).isEqualTo(false)
  }
}
