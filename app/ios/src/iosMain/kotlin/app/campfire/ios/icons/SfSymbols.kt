// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios.icons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.campfire.common.compose.icons.CampfireIcons
import app.campfire.common.compose.icons.PlatformSymbols
import app.campfire.common.compose.icons.outline.Author
import app.campfire.common.compose.icons.outline.Collections
import app.campfire.common.compose.icons.outline.FormatListBulleted
import app.campfire.common.compose.icons.outline.Home
import app.campfire.common.compose.icons.outline.Library
import app.campfire.common.compose.icons.outline.Playlists
import app.campfire.common.compose.icons.outline.Podcasts
import app.campfire.common.compose.icons.outline.Series
import app.campfire.common.compose.icons.rounded.ArrowBack
import app.campfire.common.compose.icons.rounded.AutoAwesome
import app.campfire.common.compose.icons.rounded.Bookmarks
import app.campfire.common.compose.icons.rounded.Cast
import app.campfire.common.compose.icons.rounded.Close
import app.campfire.common.compose.icons.rounded.CloudDownload
import app.campfire.common.compose.icons.rounded.Delete
import app.campfire.common.compose.icons.rounded.DeleteForever
import app.campfire.common.compose.icons.rounded.DeleteSweep
import app.campfire.common.compose.icons.rounded.Description
import app.campfire.common.compose.icons.rounded.EditAudio
import app.campfire.common.compose.icons.rounded.EditSquare
import app.campfire.common.compose.icons.rounded.Event
import app.campfire.common.compose.icons.rounded.Forward
import app.campfire.common.compose.icons.rounded.Forward10
import app.campfire.common.compose.icons.rounded.Forward30
import app.campfire.common.compose.icons.rounded.Forward5
import app.campfire.common.compose.icons.rounded.History
import app.campfire.common.compose.icons.rounded.KeyboardArrowDown
import app.campfire.common.compose.icons.rounded.LibraryAdd
import app.campfire.common.compose.icons.rounded.List
import app.campfire.common.compose.icons.rounded.MoreVert
import app.campfire.common.compose.icons.rounded.Palette
import app.campfire.common.compose.icons.rounded.Pause
import app.campfire.common.compose.icons.rounded.PhotoAlbum
import app.campfire.common.compose.icons.rounded.PlayArrow
import app.campfire.common.compose.icons.rounded.QueryStats
import app.campfire.common.compose.icons.rounded.QueueMusic
import app.campfire.common.compose.icons.rounded.Refresh
import app.campfire.common.compose.icons.rounded.Replay
import app.campfire.common.compose.icons.rounded.Replay10
import app.campfire.common.compose.icons.rounded.Replay30
import app.campfire.common.compose.icons.rounded.Replay5
import app.campfire.common.compose.icons.rounded.Search
import app.campfire.common.compose.icons.rounded.Settings
import app.campfire.common.compose.icons.rounded.SideNavigation
import app.campfire.common.compose.icons.rounded.SkipNext
import app.campfire.common.compose.icons.rounded.SkipPrevious
import app.campfire.common.compose.icons.rounded.Snooze
import app.campfire.common.compose.icons.rounded.Speed
import app.campfire.common.compose.icons.rounded.Sync
import app.campfire.common.compose.icons.rounded.Timer
import kotlin.math.min
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIImageRenderingMode
import platform.UIKit.UIImageSymbolConfiguration
import platform.UIKit.UIImageSymbolWeightMedium
import platform.posix.memcpy

/** The SF Symbol that stands in for [this], by name, or null when Campfire's own icon is used. */
internal val ImageVector.sfSymbol: String? get() = SymbolNames[name]

/** Draws SF Symbols for Compose, which can't use them itself. */
internal object SfSymbols : PlatformSymbols {
  private val cache = mutableMapOf<Triple<String, Float, Float>, ImageBitmap?>()

  @Composable
  override fun painter(icon: ImageVector, size: Dp): Painter? {
    val symbol = icon.sfSymbol ?: return null
    val density = LocalDensity.current.density
    return remember(symbol, size, density) {
      cache.getOrPut(Triple(symbol, size.value, density)) {
        render(symbol, size.value.toDouble(), density.toDouble())
      }?.let { BitmapPainter(it) }
    }
  }

  /** The symbol centered in a square, as symbols differ in both width and height. */
  private fun render(symbol: String, size: Double, scale: Double): ImageBitmap? {
    val configuration = UIImageSymbolConfiguration
      .configurationWithPointSize(size * SymbolScale, UIImageSymbolWeightMedium)
    val image = UIImage.systemImageNamed(symbol, configuration)
      ?.imageWithTintColor(UIColor.blackColor, UIImageRenderingMode.UIImageRenderingModeAlwaysOriginal)
      ?: return null

    val format = UIGraphicsImageRendererFormat().apply { this.scale = scale }
    val square = UIGraphicsImageRenderer(CGSizeMake(size, size), format).imageWithActions {
      image.size.useContents {
        val fit = min(1.0, size / maxOf(width, height))
        val drawnWidth = width * fit
        val drawnHeight = height * fit
        image.drawInRect(CGRectMake((size - drawnWidth) / 2, (size - drawnHeight) / 2, drawnWidth, drawnHeight))
      }
    }
    val png = UIImagePNGRepresentation(square) ?: return null
    return Image.makeFromEncoded(png.toByteArray()).toComposeImageBitmap()
  }

  private fun NSData.toByteArray(): ByteArray = ByteArray(length.toInt()).also { bytes ->
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
  }
}

/** How much of its square a symbol's text size takes up, so that it looks as big as Campfire's icons. */
private const val SymbolScale = 0.78

private val SymbolNames: Map<String, String> = mapOf(
  CampfireIcons.Outline.Home.name to "house",
  CampfireIcons.Outline.Library.name to "books.vertical",
  CampfireIcons.Outline.Series.name to "square.stack",
  CampfireIcons.Outline.Author.name to "person.2",
  CampfireIcons.Outline.Playlists.name to "list.bullet.rectangle",
  CampfireIcons.Outline.FormatListBulleted.name to "list.bullet",
  CampfireIcons.Outline.Podcasts.name to "dot.radiowaves.left.and.right",
  CampfireIcons.Outline.Collections.name to "folder",
  CampfireIcons.Rounded.Event.name to "calendar",
  CampfireIcons.Rounded.QueryStats.name to "chart.line.uptrend.xyaxis",
  CampfireIcons.Rounded.CloudDownload.name to "arrow.down.circle",
  CampfireIcons.Rounded.Settings.name to "gearshape",
  CampfireIcons.Rounded.SideNavigation.name to "sidebar.left",
  CampfireIcons.Rounded.ArrowBack.name to "chevron.left",
  CampfireIcons.Rounded.Close.name to "xmark",
  CampfireIcons.Rounded.KeyboardArrowDown.name to "chevron.down",
  CampfireIcons.Rounded.MoreVert.name to "ellipsis",
  CampfireIcons.Rounded.Palette.name to "paintpalette",
  CampfireIcons.Rounded.LibraryAdd.name to "plus.square.on.square",
  CampfireIcons.Rounded.Refresh.name to "arrow.clockwise",
  CampfireIcons.Rounded.Delete.name to "trash",
  CampfireIcons.Rounded.DeleteForever.name to "trash",
  CampfireIcons.Rounded.DeleteSweep.name to "trash",
  CampfireIcons.Rounded.EditSquare.name to "pencil",
  CampfireIcons.Rounded.Search.name to "magnifyingglass",
  CampfireIcons.Rounded.PhotoAlbum.name to "photo",
  CampfireIcons.Rounded.AutoAwesome.name to "sparkles",
  CampfireIcons.Rounded.Sync.name to "arrow.triangle.2.circlepath",
  CampfireIcons.Rounded.History.name to "clock.arrow.circlepath",
  CampfireIcons.Rounded.PlayArrow.name to "play.fill",
  CampfireIcons.Rounded.Pause.name to "pause.fill",
  CampfireIcons.Rounded.Replay.name to "gobackward",
  CampfireIcons.Rounded.Replay5.name to "gobackward.5",
  CampfireIcons.Rounded.Replay10.name to "gobackward.10",
  CampfireIcons.Rounded.Replay30.name to "gobackward.30",
  CampfireIcons.Rounded.Forward.name to "goforward",
  CampfireIcons.Rounded.Forward5.name to "goforward.5",
  CampfireIcons.Rounded.Forward10.name to "goforward.10",
  CampfireIcons.Rounded.Forward30.name to "goforward.30",
  CampfireIcons.Rounded.SkipPrevious.name to "backward.end.fill",
  CampfireIcons.Rounded.SkipNext.name to "forward.end.fill",
  CampfireIcons.Rounded.EditAudio.name to "waveform",
  CampfireIcons.Rounded.Bookmarks.name to "bookmark",
  CampfireIcons.Rounded.Speed.name to "gauge.with.dots.needle.67percent",
  CampfireIcons.Rounded.Timer.name to "moon.zzz",
  CampfireIcons.Rounded.Snooze.name to "moon.zzz.fill",
  CampfireIcons.Rounded.List.name to "list.bullet",
  CampfireIcons.Rounded.Description.name to "doc.text",
  CampfireIcons.Rounded.Cast.name to "airplay.audio",
  CampfireIcons.Rounded.QueueMusic.name to "text.line.first.and.arrowtriangle.forward",
)
