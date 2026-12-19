// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets.snapshot

import app.campfire.core.navigation.DeepLink

/** The links a widget opens the app with. The Swift side writes the same ones (`WidgetLinks.swift`). */
object WidgetLinks {
  const val SCHEME = "campfire"
  private const val PLAYER = "player"
  private const val ITEM = "item"

  /** [nonce] tells one tap from the next, so opening the same thing twice works both times. */
  fun parse(url: String, nonce: Long): DeepLink? {
    val path = url.substringAfter("$SCHEME://", missingDelimiterValue = "")
      .substringBefore('?')
      .trim('/')
    val segments = path.split('/')
    return when {
      segments.size == 1 && segments[0] == PLAYER -> DeepLink.ExpandPlayer(nonce)
      segments.size == 2 && segments[0] == ITEM && segments[1].isNotBlank() -> DeepLink.ItemDetail(segments[1], nonce)
      else -> null
    }
  }
}
