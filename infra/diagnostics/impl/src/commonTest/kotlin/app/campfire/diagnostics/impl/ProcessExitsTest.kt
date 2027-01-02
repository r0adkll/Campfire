// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Instant

class ProcessExitsTest {

  @Test
  fun `prints one line per exit, leaving out a zero status and an empty description`() {
    val exits = listOf(
      ProcessExit(
        time = Instant.parse("2026-12-28T03:14:15Z"),
        process = "app.campfire.android",
        pid = 4242,
        reason = "ANR",
        status = 0,
        importance = "FOREGROUND_SERVICE",
        description = "user request after error: Input dispatching timed out",
        pssKb = 180_000,
        rssKb = 260_000,
      ),
      ProcessExit(
        time = Instant.parse("2026-12-27T22:00:00Z"),
        process = "app.campfire.android",
        pid = 4100,
        reason = "SIGNALED",
        status = 9,
        importance = "CACHED",
        description = null,
        pssKb = 90_000,
        rssKb = 120_000,
      ),
    )

    assertThat(formatProcessExits(exits)).isEqualTo(
      "2026-12-28T03:14:15Z  ANR  app.campfire.android pid 4242  importance FOREGROUND_SERVICE" +
        "  pss 180000 kB rss 260000 kB  \"user request after error: Input dispatching timed out\"\n" +
        "2026-12-27T22:00:00Z  SIGNALED (status 9)  app.campfire.android pid 4100  importance CACHED" +
        "  pss 90000 kB rss 120000 kB\n",
    )
  }
}
