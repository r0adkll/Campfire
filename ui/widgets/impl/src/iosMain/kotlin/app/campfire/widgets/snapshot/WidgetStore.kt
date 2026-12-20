// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets.snapshot

import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.memScoped
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.dataWithBytes
import platform.Foundation.writeToURL

/**
 * The folder the app shares with its widget extension, which runs as a process of its own and can
 * read nothing else of the app's. Both sides name the same app group (`WidgetStore.swift`).
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal object WidgetStore {
  private const val APP_GROUP = "group.com.r0adkll.campfire"
  private const val FOLDER = "widgets"
  private const val SNAPSHOT_FILE = "snapshot.json"
  private const val COVER_PREFIX = "cover-"

  /** Null when the build isn't entitled to the app group, in which case there are no widgets to feed. */
  private val folder: NSURL? by lazy {
    val container = NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier(APP_GROUP)
    if (container == null) {
      bark(LogPriority.WARN) { "No app group container; widgets won't update" }
      return@lazy null
    }
    container.URLByAppendingPathComponent(FOLDER, isDirectory = true)?.also { url ->
      NSFileManager.defaultManager.createDirectoryAtURL(
        url,
        withIntermediateDirectories = true,
        attributes = null,
        error = null,
      )
    }
  }

  val isAvailable: Boolean get() = folder != null

  fun writeSnapshot(snapshot: WidgetSnapshot): Boolean {
    val data = NSString.create(string = snapshot.toJson()).dataUsingEncoding(NSUTF8StringEncoding) ?: return false
    return write(SNAPSHOT_FILE, data)
  }

  fun coverFileName(itemId: String): String = COVER_PREFIX + itemId.filter { it.isLetterOrDigit() || it == '-' }

  fun hasFile(name: String): Boolean {
    val path = folder?.URLByAppendingPathComponent(name)?.path ?: return false
    return NSFileManager.defaultManager.fileExistsAtPath(path)
  }

  fun writeCover(name: String, bytes: ByteArray): Boolean {
    if (bytes.isEmpty()) return false
    val data = memScoped { NSData.dataWithBytes(bytes = allocArrayOf(bytes), length = bytes.size.toULong()) }
    return write(name, data)
  }

  /** Removes every cover but those named in [keep]. */
  fun pruneCovers(keep: Set<String>) {
    val path = folder?.path ?: return
    val files = NSFileManager.defaultManager.contentsOfDirectoryAtPath(path, error = null) ?: return
    files.filterIsInstance<String>()
      .filter { it.startsWith(COVER_PREFIX) && it !in keep }
      .forEach { NSFileManager.defaultManager.removeItemAtPath("$path/$it", error = null) }
  }

  private fun write(name: String, data: NSData): Boolean {
    val url = folder?.URLByAppendingPathComponent(name) ?: return false
    // Atomically, so a widget reading at the same moment sees the old file or the new one
    return data.writeToURL(url, atomically = true)
  }
}
