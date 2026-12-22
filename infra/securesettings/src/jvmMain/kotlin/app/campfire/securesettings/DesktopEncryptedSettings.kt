// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.securesettings

import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import com.russhwolf.settings.PreferencesSettings
import com.russhwolf.settings.Settings
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import java.util.prefs.Preferences
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64 as KBase64

/**
 * [Settings] backed by the plain [Preferences] node [delegate], with every value sealed by the
 * operating system's credential store before it reaches disk. Keys are stored in the clear.
 *
 * [name] namespaces the OS credential (and the authenticated encryption AAD) so stores can't be
 * swapped with each other. [keyPrefixes] selects the legacy plaintext entries migrated on first
 * use; everything else in the shared preferences node is left untouched. Migration is idempotent
 * and throws before writing a marker if the OS vault is unavailable, so plaintext is never
 * silently discarded or rewritten in the clear.
 */
fun desktopEncryptedSettings(
  name: String,
  delegate: Preferences,
  keyPrefixes: List<String>,
): Settings = desktopEncryptedSettings(name, delegate, keyPrefixes, DesktopSecretVault::create)

internal fun desktopEncryptedSettings(
  name: String,
  delegate: Preferences,
  keyPrefixes: List<String>,
  vaultFactory: (String) -> DesktopSecretVault,
): Settings {
  val cipher = DesktopSettingsCipher(name, vaultFactory)
  return EncryptedSettings(cipher) {
    val plain = PreferencesSettings(delegate)
    migratePlaintextEntries(plain, cipher, delegate, name, keyPrefixes)
    plain
  }
}

private fun migratePlaintextEntries(
  plain: Settings,
  cipher: DesktopSettingsCipher,
  delegate: Preferences,
  name: String,
  keyPrefixes: List<String>,
) {
  val marker = "${name}_secure_settings_migrated"
  if (plain.hasKey(marker)) return

  var migrated = 0
  plain.keys
    .filter { key -> keyPrefixes.any(key::startsWith) }
    .forEach { key ->
      val value = plain.getStringOrNull(key) ?: return@forEach
      // Already sealed values are stored as Base64 of a GCM ciphertext, so only those decrypt.
      // Anything else (including non-Base64 header maps) is legacy plaintext and gets sealed.
      val alreadySealed = runCatching { KBase64.decode(value) }.getOrNull()
        ?.let { cipher.decrypt(it, key.encodeToByteArray()) != null } == true
      if (alreadySealed) return@forEach
      plain.putString(key, KBase64.encode(cipher.encrypt(value.encodeToByteArray(), key.encodeToByteArray())))
      migrated++
    }
  plain.putString(marker, "true")
  // Flush now so plaintext is removed from config.properties without waiting for the sync timer.
  delegate.flush()
  bark(DESKTOP_SECURE_SETTINGS_TAG, LogPriority.INFO) { "Encrypted $migrated legacy entries in '$name'" }
}

private class DesktopSettingsCipher(
  private val name: String,
  vaultFactory: (String) -> DesktopSecretVault,
) : SettingsCipher {

  private val vault by lazy { vaultFactory(name) }

  override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray =
    vault.seal(plaintext, namespaced(name, associatedData))

  override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray? =
    vault.unseal(ciphertext, namespaced(name, associatedData))
}

private fun namespaced(name: String, associatedData: ByteArray): ByteArray =
  "$name\u0000".encodeToByteArray() + associatedData

/**
 * OS-backed sealing for desktop settings. Unlike Android's Keystore, desktop platforms have no
 * single cross-vendor API, so each OS uses its own credential vault. All implementations fail
 * closed when the vault is unavailable — there is deliberately no plaintext fallback.
 */
internal interface DesktopSecretVault {

  fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray

  /** Returns null when [ciphertext] cannot be authenticated, including legacy plaintext. */
  fun unseal(ciphertext: ByteArray, associatedData: ByteArray): ByteArray?

  companion object {
    fun create(name: String): DesktopSecretVault {
      val os = System.getProperty("os.name").orEmpty()
      return when {
        os.startsWith("Windows", ignoreCase = true) -> WindowsDpapiVault(name)
        os.contains("Mac", ignoreCase = true) -> KeychainCliVault(name)
        os.contains("Linux", ignoreCase = true) -> SecretToolVault(name)
        else -> throw IllegalStateException(
          "No OS credential store available for $os; desktop secrets cannot be stored securely",
        )
      }
    }
  }
}

/** AES-256-GCM with a random 32-byte master key held in an OS credential vault. */
internal abstract class MasterKeyVault(
  protected val name: String,
) : DesktopSecretVault {

  private val key by lazy { loadOrCreateKey() }

  final override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, key)
    cipher.updateAAD(associatedData)
    return cipher.iv + cipher.doFinal(plaintext)
  }

  final override fun unseal(ciphertext: ByteArray, associatedData: ByteArray): ByteArray? {
    if (ciphertext.size < IV_SIZE + TAG_SIZE_BYTES) return null
    return try {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_SIZE_BITS, ciphertext, 0, IV_SIZE))
      cipher.updateAAD(associatedData)
      cipher.doFinal(ciphertext, IV_SIZE, ciphertext.size - IV_SIZE)
    } catch (_: GeneralSecurityException) {
      null
    }
  }

  protected abstract fun readMasterKey(): String?

  protected abstract fun writeMasterKey(encodedKey: String)

  private fun loadOrCreateKey(): SecretKeySpec {
    readMasterKey()?.let { encoded ->
      val decoded = runCatching { Base64.getDecoder().decode(encoded) }.getOrNull()
      if (decoded != null && decoded.size == KEY_SIZE_BYTES) return SecretKeySpec(decoded, "AES")
      bark(DESKTOP_SECURE_SETTINGS_TAG, LogPriority.WARN) {
        "Ignoring unusable master key in credential store for '$name'"
      }
    }
    val generated = ByteArray(KEY_SIZE_BYTES).also { SecureRandom().nextBytes(it) }
    val encoded = Base64.getEncoder().encodeToString(generated)
    writeMasterKey(encoded)
    // Confirm the vault actually persisted the key before using it.
    val stored = readMasterKey()
    if (stored != encoded) {
      error("Credential store did not persist the master key for '$name'")
    }
    return SecretKeySpec(generated, "AES")
  }

  private companion object {
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val KEY_SIZE_BYTES = 32
    const val TAG_SIZE_BITS = 128
    const val TAG_SIZE_BYTES = TAG_SIZE_BITS / 8
    const val IV_SIZE = 12
  }
}

internal const val DESKTOP_SECURE_SETTINGS_TAG = "DesktopEncryptedSettings"
