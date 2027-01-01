// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.securesettings

/**
 * Stores the AES master key in the macOS Keychain via `/usr/bin/security`.
 *
 * Writes run through `security -i` so the secret travels on stdin as a command stream rather than
 * in the process's argv (which is visible to other local processes). The key is scoped to the
 * user's login keychain and to the app's service/account pair.
 */
internal class KeychainCliVault(
  name: String,
) : MasterKeyVault(name) {

  private val service = "app.campfire.desktop.$name"
  private val account = System.getProperty("user.name").orEmpty()

  override fun readMasterKey(): String? {
    val result = runCommand(
      listOf("/usr/bin/security", "find-generic-password", "-a", account, "-s", service, "-w"),
    )
    return result.takeIf { it.exitCode == 0 }?.stdout?.trimEnd('\r', '\n')
  }

  override fun writeMasterKey(encodedKey: String) {
    val command = buildList {
      add("add-generic-password")
      add("-a"); add(quoted(account))
      add("-s"); add(quoted(service))
      add("-l"); add(quoted("Campfire $name"))
      add("-w"); add(quoted(encodedKey))
      add("-U")
    }
    val result = runCommand(
      listOf("/usr/bin/security", "-i"),
      stdin = command.joinToString(" ") + "\n",
    )
    if (result.exitCode != 0) {
      throw IllegalStateException("macOS Keychain refused to store the desktop master key: ${result.stderr.trim()}")
    }
  }

  private companion object {
    fun quoted(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""
  }
}
