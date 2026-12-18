// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.image

import app.campfire.core.Platform
import app.campfire.core.app.AppInitializer
import app.campfire.core.currentPlatform
import app.campfire.core.di.AppScope
import app.campfire.covers.api.OfflineCovers
import app.campfire.network.di.UserClient
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import io.ktor.client.HttpClient

@ContributesIntoSet(AppScope::class)
@Inject
class CoilAppInitializer(
  @UserClient private val httpClient: Lazy<HttpClient>,
  private val offlineCovers: OfflineCovers,
) : AppInitializer {

  override val priority: Int = AppInitializer.HIGHEST_PRIORITY

  override suspend fun onInitialize() {
    SingletonImageLoader.setSafe { context ->
      ImageLoader.Builder(context)
        .crossfade(true)
        .memoryCache {
          MemoryCache.Builder()
            .maxSizePercent(context, 0.08)
            .build()
        }
        .components {
          add(OfflineCoverInterceptor(offlineCovers))
          add(CoverSizingInterceptor())
          if (currentPlatform == Platform.IOS) add(RevalidatingInterceptor())
          add(
            KtorNetworkFetcherFactory(
              httpClient = {
                httpClient.value
              },
            ),
          )
        }
        .build()
    }
  }
}
