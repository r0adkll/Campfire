// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.core.model

/**
 * How a library's covers are shaped, from its Audiobookshelf `coverAspectRatio` setting.
 *
 * @property widthToHeight A cover's width over its height, for laying it out
 */
enum class CoverAspectRatio(val widthToHeight: Float) {
  /** A tall book cover, 1:1.6 */
  Standard(1f / 1.6f),

  /** A square cover, as audiobooks usually have, and the server's default */
  Square(1f),
  ;

  companion object {
    /** Audiobookshelf stores the setting as 0 for [Standard] and 1 for [Square] */
    fun from(setting: Int): CoverAspectRatio = if (setting == 0) Standard else Square
  }
}

val Library.coverAspect: CoverAspectRatio
  get() = CoverAspectRatio.from(coverAspectRatio)
