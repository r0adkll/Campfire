// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose.widgets

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.campfire.common.compose.layout.ContentLayout
import app.campfire.common.compose.layout.LocalContentLayout
import app.campfire.core.model.CoverAspectRatio
import app.campfire.core.model.Library
import app.campfire.core.model.MediaType
import app.campfire.core.model.preview.libraryItem
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.sharedelements.PreviewSharedElementTransitionLayout
import kotlin.test.Test

/** Covers drawn in the shape their library's settings give them. */
@OptIn(ExperimentalTestApi::class, ExperimentalSharedTransitionApi::class)
class CoverAspectRatiosTest {

  private val item = libraryItem()
  private val title = item.media.metadata.title!!

  @Test
  fun `a library's setting decides its covers' shape`() {
    val ratios = CoverAspectRatios.of(
      listOf(
        library(id = "books", coverAspectRatio = 0),
        library(id = "audiobooks", coverAspectRatio = 1),
      ),
    )

    assertThat(ratios["books"]).isEqualTo(CoverAspectRatio.Standard)
    assertThat(ratios["audiobooks"]).isEqualTo(CoverAspectRatio.Square)
  }

  @Test
  fun `covers in a library that isn't known, or in none, are square`() {
    val ratios = CoverAspectRatios.of(listOf(library(id = "books", coverAspectRatio = 0)))

    assertThat(ratios["podcasts"]).isEqualTo(CoverAspectRatio.Square)
    assertThat(ratios[null]).isEqualTo(CoverAspectRatio.Square)
  }

  @Test
  fun `a card in a library of standard covers is a tall book cover`() = runComposeUiTest {
    setCovers(libraryCoverAspectRatio = 0) {
      LibraryItemCard(item = item, modifier = Modifier.width(160.dp))
    }

    assertCoverSize(width = 160.dp, height = 256.dp)
  }

  @Test
  fun `a card in a library of square covers stays square`() = runComposeUiTest {
    setCovers(libraryCoverAspectRatio = 1) {
      LibraryItemCard(item = item, modifier = Modifier.width(160.dp))
    }

    assertCoverSize(width = 160.dp, height = 160.dp)
  }

  @Test
  fun `a sized cover keeps its height and narrows to its shape`() = runComposeUiTest {
    setCovers(libraryCoverAspectRatio = 0) {
      CoverImage(
        imageUrl = null,
        contentDescription = title,
        size = 96.dp,
        aspectRatio = coverAspectRatio(item.libraryId),
      )
    }

    assertCoverSize(width = 60.dp, height = 96.dp)
  }

  @Test
  fun `a series card's covers in a library of standard covers are tall`() = runComposeUiTest {
    setCovers(libraryCoverAspectRatio = 0) {
      ItemCollectionCard(
        name = "Series",
        description = null,
        onClick = {},
        items = listOf(item),
        itemSize = 160.dp,
      )
    }

    assertCoverSize(width = 100.dp, height = 160.dp)
  }

  @Test
  fun `a series grid card in a library of standard covers is a tall book cover`() = runComposeUiTest {
    setCovers(libraryCoverAspectRatio = 0) {
      ItemCollectionGridCard(
        name = "Series",
        items = listOf(item),
        onClick = {},
        modifier = Modifier.width(160.dp),
      )
    }

    assertCoverSize(width = 160.dp, height = 256.dp)
  }

  @Test
  fun `a series grid card in a library of square covers stays square`() = runComposeUiTest {
    setCovers(libraryCoverAspectRatio = 1) {
      ItemCollectionGridCard(
        name = "Series",
        items = listOf(item),
        onClick = {},
        modifier = Modifier.width(160.dp),
      )
    }

    assertCoverSize(width = 160.dp, height = 160.dp)
  }

  private fun ComposeUiTest.setCovers(
    libraryCoverAspectRatio: Int,
    content: @Composable () -> Unit,
  ) {
    val ratios = CoverAspectRatios.of(listOf(library(id = item.libraryId, coverAspectRatio = libraryCoverAspectRatio)))
    setContent {
      CompositionLocalProvider(
        LocalCoverAspectRatios provides ratios,
        LocalContentLayout provides ContentLayout.Root,
      ) {
        ContentWithOverlays {
          PreviewSharedElementTransitionLayout {
            content()
          }
        }
      }
    }
  }

  private fun ComposeUiTest.assertCoverSize(width: Dp, height: Dp) {
    // The cover itself, not a clickable card that merges it in
    val bounds = onNodeWithContentDescription(title, useUnmergedTree = true).getUnclippedBoundsInRoot()
    assertThat(bounds.right - bounds.left).isEqualTo(width)
    assertThat(bounds.bottom - bounds.top).isEqualTo(height)
  }

  private fun library(id: String, coverAspectRatio: Int) = Library(
    id = id,
    name = id,
    displayOrder = 0,
    icon = Library.Icon.Database,
    mediaType = MediaType.Book,
    provider = "audible",
    coverAspectRatio = coverAspectRatio,
    audiobooksOnly = false,
    createdAt = 0L,
    lastUpdate = 0L,
  )
}
