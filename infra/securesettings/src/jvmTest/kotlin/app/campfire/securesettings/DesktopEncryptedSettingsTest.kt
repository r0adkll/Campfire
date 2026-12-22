// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.securesettings

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import com.russhwolf.settings.Settings
import java.util.prefs.AbstractPreferences
import kotlin.test.Test
import kotlin.test.assertFailsWith

class DesktopEncryptedSettingsTest {

  private fun settings(
    delegate: InMemoryPreferences,
    name: String = "tokens",
    keyPrefixes: List<String> = listOf("accessToken_", "refreshToken_", "extraHeaders_"),
    vaultFactory: (String) -> DesktopSecretVault = { FakeVault() },
  ): Settings = desktopEncryptedSettings(name, delegate, keyPrefixes, vaultFactory)

  @Test
  fun `migrates legacy plaintext entries and leaves unrelated keys alone`() {
    val delegate = InMemoryPreferences().apply {
      put("accessToken_1", "secret-access-token")
      put("refreshToken_1", "secret-refresh-token")
      put("extraHeaders_1", "Authorization:|:Bearer abc;|;X-Key:|:123")
      put("windowSize", "1200x800")
    }

    val sealed = settings(delegate)

    assertThat(sealed.getStringOrNull("accessToken_1")).isEqualTo("secret-access-token")
    assertThat(sealed.getStringOrNull("refreshToken_1")).isEqualTo("secret-refresh-token")
    assertThat(sealed.getStringOrNull("extraHeaders_1")).isEqualTo("Authorization:|:Bearer abc;|;X-Key:|:123")
    assertThat(delegate.get("windowSize")).isEqualTo("1200x800")

    assertThat(delegate.get("accessToken_1").orEmpty().contains("secret-access-token")).isFalse()
    assertThat(delegate.get("refreshToken_1").orEmpty().contains("secret-refresh-token")).isFalse()
    assertThat(delegate.get("extraHeaders_1").orEmpty().contains("Bearer abc")).isFalse()
  }

  @Test
  fun `migration is idempotent`() {
    val delegate = InMemoryPreferences().apply { put("accessToken_1", "token") }

    settings(delegate).getStringOrNull("accessToken_1")
    val first = delegate.get("accessToken_1")
    val afterFirst = delegate.snapshot()

    settings(delegate).getStringOrNull("accessToken_1")

    assertThat(delegate.get("accessToken_1")).isEqualTo(first)
    assertThat(delegate.snapshot()).isEqualTo(afterFirst)
  }

  @Test
  fun `new writes are sealed and round trip every type`() {
    val delegate = InMemoryPreferences()
    val sealed = settings(delegate)

    sealed.putString("accessToken_1", "brand-new-token")
    sealed.putBoolean("hardcoverTokenInvalid_1", true)
    sealed.putInt("count", 42)

    assertThat(delegate.get("accessToken_1").orEmpty().contains("brand-new-token")).isFalse()
    assertThat(sealed.getStringOrNull("accessToken_1")).isEqualTo("brand-new-token")
    assertThat(sealed.getBooleanOrNull("hardcoverTokenInvalid_1")).isEqualTo(true)
    assertThat(sealed.getIntOrNull("count")).isEqualTo(42)
  }

  @Test
  fun `sealed value cannot be moved to another key or store`() {
    val delegate = InMemoryPreferences()
    settings(delegate).putString("accessToken_1", "token")
    val ciphertext = delegate.get("accessToken_1")

    delegate.put("accessToken_2", ciphertext)
    assertThat(settings(delegate).getStringOrNull("accessToken_2")).isNull()

    val otherDelegate = InMemoryPreferences().apply { put("accessToken_1", ciphertext) }
    // A different store's namespace/marker treats the copied blob as legacy plaintext and re-seals
    // it; the guarantee is that the original secret cannot be recovered from it.
    val fromOtherStore = settings(otherDelegate, name = "hardcover").getStringOrNull("accessToken_1")
    assertThat(fromOtherStore?.contains("token") == true).isFalse()
  }

  @Test
  fun `vault failure does not rewrite plaintext`() {
    val delegate = InMemoryPreferences().apply { put("accessToken_1", "token") }
    val failing = settings(delegate, vaultFactory = { error("no OS vault") })

    assertFailsWith<IllegalStateException> { failing.getStringOrNull("accessToken_1") }
    assertThat(delegate.get("accessToken_1")).isEqualTo("token")
    assertThat(delegate.get("tokens_secure_settings_migrated")).isNull()
  }
}

/** Minimal [java.util.prefs.Preferences] that keeps everything in memory. */
private class InMemoryPreferences : AbstractPreferences(null, "") {

  private val values = LinkedHashMap<String, String>()
  private val children = LinkedHashMap<String, InMemoryPreferences>()

  fun get(key: String): String? = values[key]

  fun snapshot(): Map<String, String> = LinkedHashMap(values)

  override fun putSpi(key: String, value: String) {
    values[key] = value
  }

  override fun getSpi(key: String): String? = values[key]

  override fun removeSpi(key: String) {
    values.remove(key)
  }

  override fun keysSpi(): Array<String> = values.keys.toTypedArray()

  override fun childrenNamesSpi(): Array<String> = children.keys.toTypedArray()

  override fun childSpi(name: String): AbstractPreferences =
    children.getOrPut(name) { InMemoryPreferences() }

  override fun removeNodeSpi() {
    values.clear()
    children.clear()
  }

  override fun syncSpi() = Unit

  override fun flushSpi() = Unit
}

/** Deterministic authenticated-encryption stand-in so the settings can be tested off-OS. */
private class FakeVault : DesktopSecretVault {

  override fun seal(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
    val mask = mask(associatedData)
    return MAGIC + associatedData.contentHashCode().toBytes() +
      ByteArray(plaintext.size) { i -> (plaintext[i].toInt() xor mask[i % mask.size].toInt()).toByte() }
  }

  override fun unseal(ciphertext: ByteArray, associatedData: ByteArray): ByteArray? {
    if (ciphertext.size < 8) return null
    if (!ciphertext.copyOfRange(0, 4).contentEquals(MAGIC)) return null
    if (!ciphertext.copyOfRange(4, 8).contentEquals(associatedData.contentHashCode().toBytes())) return null
    val masked = ciphertext.copyOfRange(8, ciphertext.size)
    val mask = mask(associatedData)
    return ByteArray(masked.size) { i -> (masked[i].toInt() xor mask[i % mask.size].toInt()).toByte() }
  }

  private fun mask(associatedData: ByteArray): ByteArray {
    var state = associatedData.contentHashCode()
    return ByteArray(32) {
      state = state * 1103515245 + 12345
      (state ushr 16).toByte()
    }
  }

  private fun Int.toBytes(): ByteArray = byteArrayOf(
    (this ushr 24).toByte(),
    (this ushr 16).toByte(),
    (this ushr 8).toByte(),
    this.toByte(),
  )

  private companion object {
    val MAGIC = byteArrayOf(0x43, 0x41, 0x4d, 0x50)
  }
}
