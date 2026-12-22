// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.convention

import java.time.Duration
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType

fun Project.configureKotlin() {
  // Configure Java to use our chosen language level. Kotlin will automatically pick this up
  configureJava()
  configureTestTimeout()
}

/**
 * Fails a test task that runs longer than any module's suite should, naming the task, instead of
 * letting a deadlocked test hold the build (and a CI job) until something outside kills it.
 */
private fun Project.configureTestTimeout() {
  tasks.withType<Test>().configureEach {
    timeout.set(Duration.ofMinutes(20))
  }
}
