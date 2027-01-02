package app.campfire.network.oidc

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import io.ktor.http.Url
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class CompleteOpenIdAuthorizationTest {

  @Test
  fun `realistic authorization url with server mobile-redirect is accepted`() = runTest {
    var capturedState: String? = null
    var capturedRedirectUri: String? = null

    val result = completeOpenIdAuthorization(
      requestAuthorizationUrl = { _, state ->
        capturedState = state
        Result.success(
          Url(
            "https://idp.example.com/authorize" +
              "?client_id=campfire" +
              "&redirect_uri=http%3A%2F%2F127.0.0.1%3A13399%2Fauth%2Fopenid%2Fmobile-redirect" +
              "&state=$state" +
              "&response_type=code",
          ),
        )
      },
      startWebFlow = { _, redirectUri ->
        capturedRedirectUri = redirectUri
        WebAuthFlowResult.Success(
          Url("campfireaudiobooks://oauth?code=abc123&state=${capturedState}"),
        )
      },
    )

    assertThat(capturedRedirectUri).isEqualTo(OAUTH_REDIRECT_URI)
    val authorization = result.getOrThrow()
    assertThat(authorization.code).isEqualTo("abc123")
    assertThat(authorization.state).isEqualTo(capturedState)
  }

  @Test
  fun `mismatched callback state is rejected`() = runTest {
    val result = completeOpenIdAuthorization(
      requestAuthorizationUrl = { _, state ->
        Result.success(Url("https://idp.example.com/authorize?state=$state"))
      },
      startWebFlow = { _, _ ->
        WebAuthFlowResult.Success(Url("campfireaudiobooks://oauth?code=abc123&state=wrong"))
      },
    )

    assertThat(result.exceptionOrNull()).isInstanceOf<OpenIdException.AuthFailure>()
  }

  @Test
  fun `cancelled browser flow is reported`() = runTest {
    val result = completeOpenIdAuthorization(
      requestAuthorizationUrl = { _, state ->
        Result.success(Url("https://idp.example.com/authorize?state=$state"))
      },
      startWebFlow = { _, _ -> WebAuthFlowResult.Cancelled },
    )

    assertThat(result.exceptionOrNull()).isInstanceOf<OpenIdException.AuthCancelled>()
  }
}
