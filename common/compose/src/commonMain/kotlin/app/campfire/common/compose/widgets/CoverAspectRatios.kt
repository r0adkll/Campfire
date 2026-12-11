// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import app.campfire.core.model.CoverAspectRatio
import app.campfire.core.model.Library
import app.campfire.core.model.LibraryId
import app.campfire.core.model.coverAspect

/**
 * How each of the account's libraries shapes its covers, as the server's library settings say.
 * A library it doesn't know of, or no library at all, gets square covers.
 */
@Immutable
class CoverAspectRatios(private val byLibrary: Map<LibraryId, CoverAspectRatio> = emptyMap()) {

  operator fun get(libraryId: LibraryId?): CoverAspectRatio =
    libraryId?.let(byLibrary::get) ?: CoverAspectRatio.Square

  override fun equals(other: Any?): Boolean = other is CoverAspectRatios && other.byLibrary == byLibrary

  override fun hashCode(): Int = byLibrary.hashCode()

  companion object {
    fun of(libraries: List<Library>): CoverAspectRatios = CoverAspectRatios(
      libraries.associate { it.id to it.coverAspect },
    )
  }
}

/** Every library's cover shape, provided from the root of the signed-in UI */
val LocalCoverAspectRatios = compositionLocalOf { CoverAspectRatios() }

/** A cover's width over its height for an item in the library [libraryId] */
@Composable
@ReadOnlyComposable
fun coverAspectRatio(libraryId: LibraryId?): Float = LocalCoverAspectRatios.current[libraryId].widthToHeight
