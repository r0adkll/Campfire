// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.auth.local

import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.db.test.testDb
import app.campfire.network.models.MediaProgress
import app.campfire.network.models.MediaType
import app.campfire.network.models.ServerSettings
import app.campfire.network.models.User
import app.campfire.network.models.UserPermissions
import app.cash.sqldelight.async.coroutines.awaitAsList
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers

class ExistingUserStorageStrategyTest {

  private val dispatchers = DispatcherProvider(
    io = Dispatchers.Default,
    databaseWrite = Dispatchers.Default,
    databaseRead = Dispatchers.Default,
    computation = Dispatchers.Default,
    main = Dispatchers.Default,
  )

  @Test
  fun signingInAgain_keepsProgressTheServerHasNotSeenYet() = testDb { db ->
    val strategy = ExistingUserStorageStrategy(db, dispatchers)
    // Where the server stood when the device was signed out mid-playback...
    strategy.store(
      user(
        progress(itemId = "listened-offline", currentTime = 100f, lastUpdate = 1_000L),
        progress(itemId = "listened-elsewhere", currentTime = 100f, lastUpdate = 1_000L),
      ),
    )
    // ...and what the device recorded after that, which never got uploaded.
    db.mediaProgressQueries.updateCurrentTime(
      currentTime = 900.0,
      lastUpdate = 5_000L,
      libraryItemId = "listened-offline",
      episodeId = "",
    )

    strategy.store(
      user(
        progress(itemId = "listened-offline", currentTime = 100f, lastUpdate = 1_000L),
        progress(itemId = "listened-elsewhere", currentTime = 400f, lastUpdate = 3_000L),
        progress(itemId = "started-elsewhere", currentTime = 50f, lastUpdate = 2_000L),
      ),
    )

    val stored = db.mediaProgressQueries.selectForUser(USER_ID).awaitAsList()
      .map { Triple(it.libraryItemId, it.currentTime, it.lastUpdate) }
    assertThat(stored).containsExactlyInAnyOrder(
      Triple("listened-offline", 900.0, 5_000L),
      Triple("listened-elsewhere", 400.0, 3_000L),
      Triple("started-elsewhere", 50.0, 2_000L),
    )
  }

  private suspend fun ExistingUserStorageStrategy.store(user: User) = store(
    serverName = "Server",
    serverUrl = "https://abs.example.com",
    serverSettings = serverSettings(),
    user = user,
    userDefaultLibraryId = "library-1",
  )

  private fun progress(itemId: String, currentTime: Float, lastUpdate: Long) = MediaProgress(
    id = "progress-$itemId",
    userId = USER_ID,
    libraryItemId = itemId,
    mediaItemId = "media-$itemId",
    mediaItemType = MediaType.Book,
    duration = 1_000f,
    progress = currentTime / 1_000f,
    currentTime = currentTime,
    isFinished = false,
    hideFromContinueListening = false,
    lastUpdate = lastUpdate,
    startedAt = 0L,
  )

  private fun user(vararg progress: MediaProgress) = User(
    id = USER_ID,
    username = "demo",
    type = "user",
    mediaProgress = progress.toList(),
    seriesHideFromContinueListening = emptyList(),
    bookmarks = emptyList(),
    isActive = true,
    isLocked = false,
    lastSeen = null,
    createdAt = 0L,
    permissions = UserPermissions(
      download = true,
      update = false,
      delete = false,
      upload = false,
      accessAllLibraries = true,
      accessAllTags = true,
      accessExplicitContent = true,
    ),
    librariesAccessible = emptyList(),
  )

  private fun serverSettings() = ServerSettings(
    id = "server-settings",
    scannerFindCovers = false,
    scannerCoverProvider = "google",
    scannerParseSubtitle = false,
    scannerPreferMatchedMetadata = false,
    scannerDisableWatcher = false,
    storeCoverWithItem = false,
    storeMetadataWithItem = false,
    metadataFileFormat = "json",
    rateLimitLoginRequests = 10,
    rateLimitLoginWindow = 600000L,
    backupSchedule = "30 1 * * *",
    backupsToKeep = 2,
    maxBackupSize = 1,
    loggerDailyLogsToKeep = 7,
    loggerScannerLogsToKeep = 2,
    homeBookshelfView = 1,
    bookshelfView = 1,
    sortingIgnorePrefix = false,
    sortingPrefixes = listOf("the"),
    chromecastEnabled = false,
    dateFormat = "MM/dd/yyyy",
    timeFormat = "HH:mm",
    language = "en-us",
    logLevel = 2,
    version = "2.36.0",
  )

  private companion object {
    const val USER_ID = "user-1"
  }
}
