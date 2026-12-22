// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.core.util

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class SafeFileNameTest {

  @Test
  fun acceptsUnreservedSegmentCharacters() {
    assertThat(isSafeFileNameSegment("li-1_aB9")).isTrue()
    assertThat(requireSafeFileNameSegment("epub", "format")).isEqualTo("epub")
  }

  @Test
  fun rejectsSeparatorsDotsAndControls() {
    val invalid = listOf(
      "",
      ".",
      "..",
      "../evil",
      "a/b",
      "a\\b",
      "a\u0000b",
      "a\nb",
      "a b",
      "a:b",
      "a%2Fb",
      "é",
    )

    invalid.forEach { value ->
      assertThat(isSafeFileNameSegment(value), "segment: $value").isFalse()
    }
  }
}
