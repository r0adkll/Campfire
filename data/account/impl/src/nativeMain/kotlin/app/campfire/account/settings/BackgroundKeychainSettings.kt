// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.account.settings

import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import com.russhwolf.settings.Settings
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.MemScope
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import platform.CoreFoundation.CFDictionaryCreate
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlock
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword

/**
 * Keychain-backed [Settings] whose items stay readable while the device is locked.
 *
 * [KeychainSettings] stores items with the keychain's default protection, "when unlocked", so a
 * read with the screen locked fails (`errSecInteractionNotAllowed`) and throws. Playback runs
 * locked for hours and needs the credentials at every track change and token refresh, so the items
 * of [service] are moved to "after first unlock" instead: when this is created, which also
 * migrates items stored by earlier versions, and again after each write, as a new item starts out
 * with the default.
 *
 * The protection class is deliberately not part of [KeychainSettings]' own queries: there it would
 * also filter reads, hiding every item that hasn't been migrated yet.
 */
@OptIn(ExperimentalSettingsImplementation::class, ExperimentalForeignApi::class)
internal class BackgroundKeychainSettings(
  private val service: String,
  private val delegate: Settings = KeychainSettings(service),
) : Settings by delegate {

  init {
    keepReadableWhileLocked()
  }

  override fun putInt(key: String, value: Int) = write { putInt(key, value) }
  override fun putLong(key: String, value: Long) = write { putLong(key, value) }
  override fun putString(key: String, value: String) = write { putString(key, value) }
  override fun putFloat(key: String, value: Float) = write { putFloat(key, value) }
  override fun putDouble(key: String, value: Double) = write { putDouble(key, value) }
  override fun putBoolean(key: String, value: Boolean) = write { putBoolean(key, value) }

  private inline fun write(put: Settings.() -> Unit) {
    delegate.put()
    keepReadableWhileLocked()
  }

  /**
   * Re-protects every item of [service]. Changing the protection needs the device unlocked, so a
   * failure while locked is left for the next write or launch to make up.
   */
  private fun keepReadableWhileLocked() = memScoped {
    val cfService = CFBridgingRetain(service)
    val query = cfDictionaryOf(kSecClass to kSecClassGenericPassword, kSecAttrService to cfService)
    val attributes = cfDictionaryOf(kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlock)
    val status = SecItemUpdate(query, attributes)
    CFRelease(attributes)
    CFRelease(query)
    CFBridgingRelease(cfService)

    if (status != errSecSuccess && status != errSecItemNotFound) {
      bark(LogPriority.WARN) { "Unable to keep keychain items of $service readable while locked: $status" }
    }
  }

  private fun MemScope.cfDictionaryOf(vararg items: Pair<CFStringRef?, CFTypeRef?>): CFDictionaryRef? {
    val keys = allocArrayOf(items.map { it.first })
    val values = allocArrayOf(items.map { it.second })
    return CFDictionaryCreate(
      kCFAllocatorDefault,
      keys.reinterpret(),
      values.reinterpret(),
      items.size.convert(),
      kCFTypeDictionaryKeyCallBacks.ptr,
      kCFTypeDictionaryValueCallBacks.ptr,
    )
  }
}
