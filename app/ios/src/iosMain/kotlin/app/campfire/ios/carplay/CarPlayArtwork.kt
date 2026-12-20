// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.carplay

import app.campfire.account.api.UrlHydrator
import app.campfire.audioplayer.impl.browse.BrowseEntry
import app.campfire.audioplayer.impl.mediaitem.ArtworkLoader
import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.di.UserScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.core.model.LibraryItem
import app.campfire.covers.api.OfflineCovers
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import platform.CarPlay.CPListItem
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSCache
import platform.UIKit.UIImage

/**
 * Cover art for the rows of a CarPlay list. Downloaded items use the cover kept on the device, so
 * they still have one with no connection; everything else is fetched from the server at
 * thumbnail size and remembered for as long as the system has memory to spare.
 */
@SingleIn(UserScope::class)
@Inject
class CarPlayArtwork(
  private val artworkLoader: ArtworkLoader,
  private val offlineCovers: OfflineCovers,
  private val urlHydrator: UrlHydrator,
  private val dispatcherProvider: DispatcherProvider,
) {

  private val cache = NSCache().apply { countLimit = CACHE_SIZE }

  // A list can hold hundreds of rows; keep the fetches from crowding out the audio stream
  private val fetches = Semaphore(CONCURRENT_FETCHES)

  suspend fun load(entry: BrowseEntry): UIImage? = when (entry) {
    is BrowseEntry.Category -> null
    is BrowseEntry.Item -> load(entry.item)
    is BrowseEntry.SeriesFolder -> entry.coverItem?.let { load(it) }
    is BrowseEntry.CollectionFolder -> entry.coverItem?.let { load(it) }
    is BrowseEntry.PlaylistFolder -> entry.coverItem?.let { load(it) }
    is BrowseEntry.AuthorFolder -> entry.author.imagePath?.let {
      loadUrl(urlHydrator.hydrateAuthor(entry.author.id, entry.author.updatedAt))
    }
  }

  private suspend fun load(item: LibraryItem): UIImage? {
    val url = item.media.coverImageUrl
    cached(url)?.let { return it }

    val kept = offlineCovers.get(item.id)?.path?.let { UIImage.imageWithContentsOfFile(it) }?.asThumbnail()
    if (kept != null) {
      cache.setObject(kept, forKey = url)
      return kept
    }
    return loadUrl(url)
  }

  private suspend fun loadUrl(url: String): UIImage? {
    cached(url)?.let { return it }
    return fetches.withPermit {
      // Another row may have fetched the same cover while this one waited its turn
      cached(url)?.let { return@withPermit it }
      if (pausedUntil?.hasNotPassedNow() == true) return@withPermit null

      val image = artworkLoader.loadImage(url, THUMBNAIL_WIDTH)?.asThumbnail()
      if (image != null) {
        failuresInARow = 0
        cache.setObject(image, forKey = url)
      } else if (++failuresInARow >= FAILURES_BEFORE_PAUSE) {
        // The server is unreachable or turning requests away; more of them only makes that worse
        bark(LogPriority.WARN) { "Cover fetches keep failing; pausing them for $PAUSE" }
        failuresInARow = 0
        pausedUntil = TimeSource.Monotonic.markNow() + PAUSE
      }
      image
    }
  }

  // Both only touched from the main thread, where CarPlay's rows ask for their covers
  private var failuresInARow = 0
  private var pausedUntil: TimeMark? = null

  /**
   * This image decoded and scaled to what a list row shows. CarPlay sends a row's image over to
   * the car's screen, and one left as the server's compressed file gets decoded there on the main
   * thread, at full size, for every row.
   */
  @OptIn(ExperimentalForeignApi::class)
  private suspend fun UIImage.asThumbnail(): UIImage? {
    val (width, height) = size.useContents { width to height }
    if (width <= 0.0 || height <= 0.0) return null

    val scale = minOf(rowImagePixels / width, rowImagePixels / height, 1.0)
    val thumbnail = withContext(dispatcherProvider.computation) {
      imageByPreparingThumbnailOfSize(CGSizeMake(width * scale, height * scale))
    }
    if (thumbnail == null) bark(LogPriority.WARN) { "Unable to decode a ${width}x$height cover for CarPlay" }
    return thumbnail
  }

  /** The longest side a row's image is drawn at, in the pixels of the densest car screen. */
  @OptIn(ExperimentalForeignApi::class)
  private val rowImagePixels: Double by lazy {
    CPListItem.maximumImageSize.useContents { maxOf(width, height) } * MAX_SCREEN_SCALE
  }

  private fun cached(url: String): UIImage? = cache.objectForKey(url) as? UIImage

  private companion object {
    const val CACHE_SIZE = 300uL
    const val CONCURRENT_FETCHES = 2
    const val FAILURES_BEFORE_PAUSE = 3
    val PAUSE = 1.minutes
    const val THUMBNAIL_WIDTH = 200
    const val MAX_SCREEN_SCALE = 3.0
  }
}
