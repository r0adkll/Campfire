// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.core.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class CoverAspectRatioTest {

  @Test
  fun `a library set to 0 has standard book covers`() {
    assertThat(CoverAspectRatio.from(0)).isEqualTo(CoverAspectRatio.Standard)
    assertThat(CoverAspectRatio.Standard.widthToHeight).isEqualTo(0.625f)
  }

  @Test
  fun `a library set to 1 has square covers`() {
    assertThat(CoverAspectRatio.from(1)).isEqualTo(CoverAspectRatio.Square)
    assertThat(CoverAspectRatio.Square.widthToHeight).isEqualTo(1f)
  }

  @Test
  fun `a setting the server doesn't define falls back to square covers`() {
    assertThat(CoverAspectRatio.from(7)).isEqualTo(CoverAspectRatio.Square)
  }

  @Test
  fun `a library's covers follow its setting`() {
    assertThat(library(coverAspectRatio = 0).coverAspect).isEqualTo(CoverAspectRatio.Standard)
    assertThat(library(coverAspectRatio = 1).coverAspect).isEqualTo(CoverAspectRatio.Square)
  }

  private fun library(coverAspectRatio: Int) = Library(
    id = "library",
    name = "Library",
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
