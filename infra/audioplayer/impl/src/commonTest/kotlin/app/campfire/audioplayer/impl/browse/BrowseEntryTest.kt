// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.impl.browse

import app.campfire.core.model.LibraryItem
import app.campfire.core.model.Series
import app.campfire.core.model.SeriesSequence
import app.campfire.core.model.preview.libraryItem
import app.campfire.settings.api.AndroidAutoCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class BrowseEntryTest {

  // Car hosts remember these ids (a pinned tab, the last browsed folder), so they must not drift
  @Test
  fun `category ids are the ids car hosts already know`() {
    assertEquals(
      mapOf(
        AndroidAutoCategory.Home to "home-campfire",
        AndroidAutoCategory.Shows to "shows-campfire",
        AndroidAutoCategory.Series to "series-campfire",
        AndroidAutoCategory.Authors to "authors-campfire",
        AndroidAutoCategory.Playlists to "playlists-campfire",
        AndroidAutoCategory.Collections to "collections-campfire",
        AndroidAutoCategory.Downloads to "downloads-campfire",
      ),
      AndroidAutoCategory.entries.associateWith { BrowseEntry.Category(it, isGridLayout = false).id },
    )
  }

  @Test
  fun `a book is played by its library item id`() {
    val entry = BrowseEntry.Item(libraryItem(id = "li_book"))

    assertEquals("li_book", entry.id)
    assertFalse(entry.isFolder)
  }

  @Test
  fun `a series opens under the series prefix`() {
    assertEquals("series_ser_1", BrowseEntry.SeriesFolder(series()).id)
  }

  @Test
  fun `a series is pictured by its first book in order`() {
    val second = libraryItem(id = "second", seriesSequence = SeriesSequence("2", "Series", 2.0))
    val first = libraryItem(id = "first", seriesSequence = SeriesSequence("1", "Series", 1.0))

    assertEquals("first", BrowseEntry.SeriesFolder(series(books = listOf(second, first))).coverItem?.id)
  }

  @Test
  fun `a series without loaded books has no cover`() {
    assertNull(BrowseEntry.SeriesFolder(series(books = null)).coverItem)
  }

  private fun series(books: List<LibraryItem>? = null) = Series(
    id = "ser_1",
    name = "Series",
    description = null,
    addedAt = 0L,
    updatedAt = 0L,
    books = books,
  )
}
