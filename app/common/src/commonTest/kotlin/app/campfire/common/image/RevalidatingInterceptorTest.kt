// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.image

import assertk.assertThat
import assertk.assertions.isEqualTo
import coil3.Image
import coil3.PlatformContext
import coil3.intercept.Interceptor
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.Size
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class RevalidatingInterceptorTest {

  private val interceptor = RevalidatingInterceptor()

  @Test
  fun asks_for_revalidation() = runTest {
    val chain = FakeChain(ImageRequest.Builder(PlatformContext.INSTANCE).data("https://example.com/a.png").build())
    interceptor.intercept(chain)
    assertThat(chain.proceeded?.httpHeaders?.get("Cache-Control")).isEqualTo("no-cache")
  }

  @Test
  fun keeps_the_request_and_its_other_headers() = runTest {
    val original = ImageRequest.Builder(PlatformContext.INSTANCE)
      .data("https://example.com/a.png")
      .httpHeaders(NetworkHeaders.Builder().set("Accept", "image/webp").build())
      .build()
    val chain = FakeChain(original)
    interceptor.intercept(chain)
    assertThat(chain.proceeded?.data).isEqualTo("https://example.com/a.png")
    assertThat(chain.proceeded?.httpHeaders?.get("Accept")).isEqualTo("image/webp")
  }

  private class FakeChain(
    override val request: ImageRequest,
    private val root: FakeChain? = null,
  ) : Interceptor.Chain {
    override val size: Size = Size.ORIGINAL
    var proceeded: ImageRequest? = null

    override fun withRequest(request: ImageRequest): Interceptor.Chain = FakeChain(request, root ?: this)

    override fun withSize(size: Size): Interceptor.Chain = this

    override suspend fun proceed(): ImageResult {
      (root ?: this).proceeded = request
      return SuccessResult(image = NoopImage, request = request)
    }
  }

  private object NoopImage : Image {
    override val size: Long = 0
    override val width: Int = 1
    override val height: Int = 1
    override val shareable: Boolean = true
    override fun draw(canvas: coil3.Canvas) = Unit
  }
}
