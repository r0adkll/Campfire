// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.account.settings

import app.campfire.core.di.AppScope
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * Component to be implemented by platform configurations and
 * then used to contribute a DI component to provide the settings
 */
actual interface PlatformTokenSettingsComponent {

  @SingleIn(AppScope::class)
  @Provides
  @TokenSettings
  fun provideTokenSettings(): Settings = BackgroundKeychainSettings("app.campfire.app.tokens")

  @SingleIn(AppScope::class)
  @Provides
  @ExtraHeaderSettings
  fun provideExtraHeadersSettings(): Settings = BackgroundKeychainSettings("app.campfire.app.extraHeaders")
}
