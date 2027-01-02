// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class ThreadNameTest {

  @Test
  fun `reports the calling thread's name`() {
    var seen: String? = null
    Thread({ seen = currentThreadName() }, "campfire-test-thread").apply {
      start()
      join()
    }

    assertThat(seen).isEqualTo("campfire-test-thread")
  }
}
