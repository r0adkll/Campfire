// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.core.logging

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class HeartwoodTest {

  private class RecordingBark(private val evaluate: Boolean = true) : Heartwood.Bark {
    val messages = mutableListOf<String>()

    override fun log(priority: LogPriority, tag: String?, extras: Extras?, message: () -> String) {
      if (evaluate) messages += message()
    }
  }

  private val grown = mutableListOf<Heartwood.Bark>()

  private fun grow(evaluate: Boolean = true) = RecordingBark(evaluate).also {
    Heartwood.grow(it)
    grown += it
  }

  @BeforeTest
  fun setup() {
    LogRedaction.enabled = true
    LogRedaction.clear()
  }

  @AfterTest
  fun teardown() {
    grown.forEach { Heartwood.shrink(it) }
    LogRedaction.clear()
  }

  @Test
  fun a_line_is_built_once_however_many_barks_read_it() {
    val first = grow()
    val second = grow()
    var built = 0

    bark("Tag", throwable = IllegalStateException("kaboom")) {
      built++
      "hello"
    }

    assertThat(built).isEqualTo(1)
    assertThat(first.messages.single()).contains("hello\n")
    assertThat(first.messages.single()).contains("kaboom")
    assertThat(second.messages).isEqualTo(first.messages)
  }

  @Test
  fun a_line_no_bark_reads_is_never_built() {
    grow(evaluate = false)
    var built = 0

    bark("Tag") {
      built++
      "hello"
    }

    assertThat(built).isEqualTo(0)
  }

  @Test
  fun message_and_stacktrace_are_redacted() {
    val recorder = grow()

    bark("Tag", throwable = IllegalStateException("GET https://abs.example.com/b")) {
      "GET https://abs.example.com/a"
    }

    assertThat(recorder.messages.single().contains("abs.example.com")).isEqualTo(false)
  }
}
