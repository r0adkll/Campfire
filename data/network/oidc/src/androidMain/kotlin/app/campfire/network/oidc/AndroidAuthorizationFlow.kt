// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.network.oidc

import android.app.Application
import app.campfire.network.AuthAudioBookShelfApi

class AndroidAuthorizationFlow(
  private val application: Application,
  private val authApi: AuthAudioBookShelfApi,
  private val launcher: StartActivityForResultFlowLauncher,
) : AuthorizationFlow {

  override suspend fun getAuthorization(
    serverUrl: String,
    extraHeaders: Map<String, String>?,
  ): Result<OpenIdAuthorization> {
    val webFlow = ActivityWebAuthFlow(
      context = application,
      launcher = launcher,
    )
    return completeOpenIdAuthorization(
      requestAuthorizationUrl = { pkce, state ->
        authApi.requestAuthorizationUrl(serverUrl, pkce, state, extraHeaders)
      },
      startWebFlow = webFlow::startWebFlow,
    )
  }
}
