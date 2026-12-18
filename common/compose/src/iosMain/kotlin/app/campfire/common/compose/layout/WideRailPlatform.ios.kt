// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose.layout

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cValue
import platform.Foundation.NSOperatingSystemVersion
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIDevice
import platform.UIKit.UIUserInterfaceIdiomPad

@OptIn(ExperimentalForeignApi::class)
actual val platformUsesWideRail: Boolean by lazy {
  val glassBars = cValue<NSOperatingSystemVersion> { majorVersion = 26 }
  UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad &&
    NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(glassBars)
}

actual val platformUsesWideRailFromMedium: Boolean get() = platformUsesWideRail
