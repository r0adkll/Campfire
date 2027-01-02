// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.account.settings

import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import com.russhwolf.settings.Settings
import kotlinx.cinterop.BetaInteropApi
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
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlock
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecValueData
import platform.darwin.OSStatus

/**
 * Keychain-backed [Settings] whose items stay readable and writable while the device is locked.
 *
 * [KeychainSettings] stores items with the keychain's default protection, "when unlocked", so with
 * the screen locked a read fails (`errSecInteractionNotAllowed`) and throws. So does a write, even
 * to an item that is already readable: it tries to add the item first, with the default protection,
 * which the keychain refuses while locked. Playback runs locked for hours, reading the credentials
 * at every track change and storing a rotated token pair at every refresh, and a pair that can't be
 * stored is lost, which signs the user out at the refresh after it.
 *
 * So the items of [service] are kept at "after first unlock" instead: existing ones are moved when
 * this is created, which migrates items stored by earlier versions, and strings (all that the
 * credential stores write) are written here rather than by [KeychainSettings], updating the item in
 * place or adding it with that protection.
 *
 * The protection class is deliberately not part of [KeychainSettings]' own queries: there it would
 * also filter reads, hiding every item that hasn't been migrated yet.
 */
@OptIn(ExperimentalSettingsImplementation::class, ExperimentalForeignApi::class, BetaInteropApi::class)
internal class BackgroundKeychainSettings(
  private val service: String,
  private val delegate: Settings = KeychainSettings(service),
) : Settings by delegate {

  init {
    keepReadableWhileLocked()
  }

  override fun putInt(key: String, value: Int) = write { putInt(key, value) }
  override fun putLong(key: String, value: Long) = write { putLong(key, value) }
  override fun putFloat(key: String, value: Float) = write { putFloat(key, value) }
  override fun putDouble(key: String, value: Double) = write { putDouble(key, value) }
  override fun putBoolean(key: String, value: Boolean) = write { putBoolean(key, value) }

  /**
   * Stores [value] the way [KeychainSettings] does (UTF-8 data under the account [key]), so it
   * reads back through [delegate], but without its add-first attempt.
   */
  override fun putString(key: String, value: String) = memScoped {
    val cfService = CFBridgingRetain(service)
    val cfKey = CFBridgingRetain(key)
    val cfValue = CFBridgingRetain(NSString.create(string = value).dataUsingEncoding(NSUTF8StringEncoding))
    try {
      val item = arrayOf<Pair<CFStringRef?, CFTypeRef?>>(
        kSecClass to kSecClassGenericPassword,
        kSecAttrService to cfService,
        kSecAttrAccount to cfKey,
      )
      val protection: Pair<CFStringRef?, CFTypeRef?> = kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlock

      var status = secItemUpdate(query = item, attributes = arrayOf(kSecValueData to cfValue, protection))
      if (status != errSecSuccess && status != errSecItemNotFound) {
        // Moving an item that still has the default protection needs the device unlocked. Keep
        // the new value at least; the next unlocked launch moves the item.
        status = secItemUpdate(query = item, attributes = arrayOf(kSecValueData to cfValue))
      }
      if (status == errSecItemNotFound) {
        val newItem = cfDictionaryOf(*item, kSecValueData to cfValue, protection)
        status = SecItemAdd(newItem, null)
        CFRelease(newItem)
      }
      check(status == errSecSuccess) { "Keychain error $status" }
    } finally {
      CFBridgingRelease(cfValue)
      CFBridgingRelease(cfKey)
      CFBridgingRelease(cfService)
    }
  }

  /** Not used by the credential stores, which only write strings; these still go through [delegate]. */
  private inline fun write(put: Settings.() -> Unit) {
    delegate.put()
    keepReadableWhileLocked()
  }

  /**
   * Re-protects every item of [service]. Changing the protection needs the device unlocked, so a
   * failure while locked is left for the next launch to make up.
   */
  private fun keepReadableWhileLocked() = memScoped {
    val cfService = CFBridgingRetain(service)
    val status = secItemUpdate(
      query = arrayOf(kSecClass to kSecClassGenericPassword, kSecAttrService to cfService),
      attributes = arrayOf(kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlock),
    )
    CFBridgingRelease(cfService)

    if (status != errSecSuccess && status != errSecItemNotFound) {
      bark(LogPriority.WARN) { "Unable to keep keychain items of $service readable while locked: $status" }
    }
  }

  private fun MemScope.secItemUpdate(
    query: Array<Pair<CFStringRef?, CFTypeRef?>>,
    attributes: Array<Pair<CFStringRef?, CFTypeRef?>>,
  ): OSStatus {
    val cfQuery = cfDictionaryOf(*query)
    val cfAttributes = cfDictionaryOf(*attributes)
    val status = SecItemUpdate(cfQuery, cfAttributes)
    CFRelease(cfAttributes)
    CFRelease(cfQuery)
    return status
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
