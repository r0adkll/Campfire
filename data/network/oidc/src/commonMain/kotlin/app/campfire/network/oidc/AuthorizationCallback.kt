// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.network.oidc

import io.ktor.http.Url

/** The only redirect URI Campfire registers for OpenID sign-in (see the Android manifest). */
internal const val OAUTH_REDIRECT_URI = "campfireaudiobooks://oauth"

/**
 * Validates the browser's authorization callback against the [expectedState] generated for this
 * flow and the app's registered [OAUTH_REDIRECT_URI].
 *
 * Checks the `error` response first, then that the callback URI matches the registered redirect
 * URI by parsed components (not a string prefix), then that `state` matches exactly and `code` is
 * present. On success the generated [expectedState] is returned rather than the untrusted value
 * echoed by the callback.
 */
internal fun validateAuthorizationCallback(
  responseUrl: Url?,
  expectedState: String,
  codeVerifier: String,
  redirectUri: String? = OAUTH_REDIRECT_URI,
): Result<OpenIdAuthorization> {
  getErrorResult<OpenIdAuthorization>(responseUrl)?.let { return it }
  val url = responseUrl ?: return Result.failure(
    OpenIdException.AuthFailure("No URI in callback from browser."),
  )

  if (redirectUri == null || !isOAuthRedirectUri(redirectUri) || !url.isOAuthCallback()) {
    return Result.failure(
      OpenIdException.AuthFailure("Authorization callback did not match the expected redirect URI."),
    )
  }

  val returnedState = url.parameters["state"]
  if (returnedState == null || returnedState != expectedState) {
    return Result.failure(OpenIdException.AuthFailure("Authorization state did not match the request."))
  }

  val code = url.parameters["code"]?.takeIf(String::isNotBlank)
    ?: return Result.failure(OpenIdException.AuthFailure("Authorization callback did not include a code."))

  return Result.success(
    OpenIdAuthorization(
      codeVerifier = codeVerifier,
      code = code,
      state = expectedState,
    ),
  )
}

/** Whether [uri] is exactly Campfire's registered custom-scheme redirect URI. */
internal fun isOAuthRedirectUri(uri: String): Boolean =
  runCatching { Url(uri).isOAuthCallback() }.getOrDefault(false)

private fun Url.isOAuthCallback(): Boolean = matchesLocation(Url(OAUTH_REDIRECT_URI))

/** Compares scheme, authority and path, ignoring a trailing slash; query parameters are allowed. */
private fun Url.matchesLocation(expected: Url): Boolean =
  protocol.name.equals(expected.protocol.name, ignoreCase = true) &&
    host.equals(expected.host, ignoreCase = true) &&
    specifiedPort == expected.specifiedPort &&
    user == null &&
    password == null &&
    fragment.isEmpty() &&
    encodedPath.trimEnd('/') == expected.encodedPath.trimEnd('/')
