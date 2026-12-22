// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.account.storage

import app.campfire.account.api.LocalServerUrls
import app.campfire.account.settings.ExtraHeaderSettings
import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogRedaction
import app.campfire.core.model.UserId
import com.russhwolf.settings.ExperimentalSettingsApi
import com.russhwolf.settings.Settings
import com.russhwolf.settings.coroutines.toSuspendSettings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Keeps each account's local server address alongside its extra headers. The HTTP clients ask for
 * it on every request to the server, so reads after the first come from memory.
 */
@OptIn(ExperimentalSettingsApi::class)
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class SettingsLocalServerUrls(
  @ExtraHeaderSettings private val accountSettings: Settings,
  private val dispatcherProvider: DispatcherProvider,
) : LocalServerUrls {

  private val settings by lazy {
    accountSettings.toSuspendSettings(dispatcherProvider.io)
  }

  // null in the map means "read, and there's none"; a missing key means "not read yet"
  private val cache = MutableStateFlow<Map<UserId, String?>>(emptyMap())

  override suspend fun get(userId: UserId): String? {
    val cached = cache.value
    if (userId in cached) return cached[userId]
    val stored = settings.getStringOrNull(storageKey(userId))?.takeIf { it.isNotBlank() }
    stored?.let(LogRedaction::registerServerUrl)
    cache.update { it + (userId to stored) }
    return stored
  }

  override suspend fun set(userId: UserId, url: String?) {
    val value = url?.trim()?.takeIf { it.isNotEmpty() }
    if (value == null) {
      settings.remove(storageKey(userId))
    } else {
      // Kept out of logs and crash reports like the sign-in address
      LogRedaction.registerServerUrl(value)
      settings.putString(storageKey(userId), value)
    }
    cache.update { it + (userId to value) }
  }

  override fun observe(userId: UserId): Flow<String?> =
    cache
      .map { get(userId) }
      .distinctUntilChanged()

  private fun storageKey(userId: UserId): String = "localServerUrl_$userId"
}
