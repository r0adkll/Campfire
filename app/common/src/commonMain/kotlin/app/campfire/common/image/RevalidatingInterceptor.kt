// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.image

import coil3.intercept.Interceptor
import coil3.network.httpHeaders
import coil3.request.ImageResult

/**
 * Has every image request check with the server before a copy in the HTTP client's cache is used.
 *
 * Only iOS needs it. Off the JVM, Ktor 3.6 runs a streamed response's handler on the response's
 * own dispatcher, and a response made from its `HttpCache` has none, so Coil's fetch of anything
 * that cache holds threw a `NullPointerException` and the image stayed blank. A response to a
 * conditional request comes from the engine and has one, including when the answer is "not
 * modified" and the cached body is used after all.
 */
class RevalidatingInterceptor : Interceptor {

  override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
    val headers = chain.request.httpHeaders.newBuilder()
      .set("Cache-Control", "no-cache")
      .build()
    val request = chain.request.newBuilder()
      .httpHeaders(headers)
      .build()
    return chain.withRequest(request).proceed()
  }
}
