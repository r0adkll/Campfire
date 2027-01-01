// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.securesettings

import java.io.File
import java.util.concurrent.TimeUnit

internal data class CommandResult(
  val exitCode: Int,
  val stdout: String,
  val stderr: String,
)

internal fun runCommand(
  command: List<String>,
  stdin: String? = null,
  timeoutSeconds: Long = 15,
): CommandResult {
  val process = ProcessBuilder(command)
    .redirectErrorStream(false)
    .start()
  stdin?.let { input ->
    process.outputStream.use { it.write(input.toByteArray()) }
  }
  val stdout = process.inputStream.bufferedReader().use { it.readText() }
  val stderr = process.errorStream.bufferedReader().use { it.readText() }
  if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
    process.destroyForcibly()
    throw IllegalStateException("${File(command.first()).name} timed out while accessing the OS credential store")
  }
  return CommandResult(process.exitValue(), stdout, stderr)
}
