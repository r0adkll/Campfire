// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.securesettings

/**
 * Stores the AES master key in the Linux desktop secret service (GNOME Keyring / KWallet via
 * libsecret) using `secret-tool`. The secret is passed on stdin, never as a command argument.
 *
 * Requires a running secret service and `secret-tool` on PATH; when either is missing this fails
 * closed rather than writing plaintext to disk.
 */
internal class SecretToolVault(
  name: String,
) : MasterKeyVault(name) {

  private val attributes = listOf("application", "campfire", "service", "app.campfire.desktop.$name")
  private val label = "Campfire $name"

  override fun readMasterKey(): String? {
    val result = runCommand(listOf("secret-tool", "lookup", *attributes.toTypedArray()))
    return result.takeIf { it.exitCode == 0 }?.stdout?.trimEnd('\r', '\n')
  }

  override fun writeMasterKey(encodedKey: String) {
    val result = runCommand(
      listOf("secret-tool", "store", "--label=$label", *attributes.toTypedArray()),
      stdin = encodedKey,
    )
    if (result.exitCode != 0) {
      throw IllegalStateException("secret-tool could not store the desktop master key: ${result.stderr.trim()}")
    }
  }
}
