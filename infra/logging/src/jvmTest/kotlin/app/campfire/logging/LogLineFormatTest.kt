// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import app.campfire.core.logging.LogPriority
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class LogLineFormatTest {

  private val instant = Instant.parse("2026-12-23T11:04:05.007Z")
  private val pacific = TimeZone.of("America/Los_Angeles")

  @Test
  fun `timestamp is local time with its offset`() {
    assertThat(formatTimestamp(instant, pacific)).isEqualTo("2026-12-23T03:04:05.007-08:00")
    assertThat(formatTimestamp(instant, TimeZone.UTC)).isEqualTo("2026-12-23T11:04:05.007Z")
  }

  @Test
  fun `single line with extras`() {
    val line = formatLine(instant, pacific, LogPriority.WARN, "main", "Player", mapOf("a" to "1", "b" to "2"), "hi")

    assertThat(line).isEqualTo("2026-12-23T03:04:05.007-08:00 W [main] Player: hi {a=1, b=2}\n")
  }

  @Test
  fun `continuation lines are indented and a missing tag shows as a dash`() {
    val line = formatLine(instant, pacific, LogPriority.ERROR, "io", null, null, "failed\nat a\nat b\n")

    assertThat(line).isEqualTo(
      "2026-12-23T03:04:05.007-08:00 E [io] -: failed\n" +
        "  at a\n" +
        "  at b\n",
    )
  }
}
