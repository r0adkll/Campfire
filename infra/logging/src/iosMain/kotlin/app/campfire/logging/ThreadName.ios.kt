// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

import platform.Foundation.NSThread

internal actual fun currentThreadName(): String {
  val thread = NSThread.currentThread
  return when {
    thread.isMainThread -> "main"
    !thread.name.isNullOrEmpty() -> thread.name!!
    else -> "thread"
  }
}
