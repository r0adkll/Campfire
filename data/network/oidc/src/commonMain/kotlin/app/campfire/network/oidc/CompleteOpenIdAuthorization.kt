package app.campfire.network.oidc

import app.campfire.network.oidc.crypto.Pkce
import io.ktor.http.Url
import org.publicvalue.multiplatform.oidc.encodeForPKCE
import org.publicvalue.multiplatform.oidc.secureRandomBytes

/**
 * Runs the OpenID authorization flow:
 * 1) fetch the authorization URL from the server (which passes its `mobile-redirect` URL to the IdP),
 * 2) open it in the browser and wait for the app's custom-scheme callback,
 * 3) validate the callback's state and code against this request.
 *
 * The authorization URL's `redirect_uri` is intentionally not validated: Audiobookshelf rejects
 * non-allowlisted redirect URIs itself, and the provider-facing redirect is the server's
 * `/auth/openid/mobile-redirect` (not the app's custom scheme).
 */
internal suspend fun completeOpenIdAuthorization(
  requestAuthorizationUrl: suspend (pkce: Pkce, state: String) -> Result<Url>,
  startWebFlow: suspend (requestUrl: Url, redirectUri: String) -> WebAuthFlowResult,
): Result<OpenIdAuthorization> {
  val pkce = Pkce()
  val state = secureRandomBytes().encodeForPKCE()

  val requestUrl = requestAuthorizationUrl(pkce, state).getOrElse { return Result.failure(it) }

  return when (val result = startWebFlow(requestUrl, OAUTH_REDIRECT_URI)) {
    is WebAuthFlowResult.Success -> validateAuthorizationCallback(
      responseUrl = result.responseUrl,
      expectedState = state,
      codeVerifier = pkce.codeVerifier,
    )

    WebAuthFlowResult.Cancelled -> Result.failure(OpenIdException.AuthCancelled())
  }
}
