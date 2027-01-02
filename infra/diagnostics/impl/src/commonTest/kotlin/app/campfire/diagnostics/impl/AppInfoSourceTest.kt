// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.app.BuildCommit
import app.campfire.core.logging.LogRedaction
import app.campfire.diagnostics.api.ReportBuilder
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path

class AppInfoSourceTest {

  private val texts = mutableMapOf<String, String>()
  private val builder = object : ReportBuilder {
    override fun text(name: String, content: String) {
      texts[name] = content
    }

    override fun file(name: String, source: Path) = error("about.txt is text")
  }

  @AfterTest
  fun tearDown() {
    LogRedaction.enabled = true
  }

  @Test
  fun `describes the build, the device and how the logs were collected`() = runTest {
    val commit = BuildCommit(
      time = Instant.parse("2026-11-24T10:00:00Z"),
      sha = "220c0be",
      subject = "Fix the thing",
    )

    AppInfoSource(applicationInfo(commit = commit), FakeDiagnosticLogs(enabled = true), FixedTime()).contribute(builder)

    assertThat(texts.keys.toList()).containsExactly("about.txt")
    assertThat(texts.getValue("about.txt")).isEqualTo(
      """
      Campfire 1.4.0 (1040099) Alpha [220c0be]
      Package: app.campfire.android
      Commit time: 2026-11-24T10:00:00Z
      Commit subject: Fix the thing
      Debug build: false
      Device: Google Pixel 9 (Android 16, SDK 36)
      Collected: 2026-12-28T14:32:10Z
      Diagnostic logs: collecting
      Log redaction: on

      """.trimIndent(),
    )
  }

  @Test
  fun `says so when the logs were written unredacted`() = runTest {
    LogRedaction.enabled = false

    AppInfoSource(applicationInfo(commit = null), FakeDiagnosticLogs(), FixedTime()).contribute(builder)

    assertThat(texts.getValue("about.txt")).isEqualTo(
      """
      Campfire 1.4.0 (1040099) Alpha
      Package: app.campfire.android
      Debug build: false
      Device: Google Pixel 9 (Android 16, SDK 36)
      Collected: 2026-12-28T14:32:10Z
      Diagnostic logs: off
      Log redaction: OFF - logs contain server addresses

      """.trimIndent(),
    )
  }

  @Test
  fun `a device without a model is named by its OS`() {
    val desktop = applicationInfo(manufacturer = null, model = null).copy(
      osName = "Mac OS X",
      osVersion = "15.1",
      osRelease = null,
      sdkVersion = null,
    )

    assertThat(desktop.deviceLabel()).isEqualTo("Mac OS X 15.1")
    assertThat(applicationInfo(manufacturer = null).deviceLabel()).isEqualTo("Pixel 9 (Android 16, SDK 36)")
  }
}
