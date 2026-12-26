// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.auth.local

import app.campfire.CampfireDatabase
import app.campfire.auth.di.ExistingUser
import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.di.AppScope
import app.campfire.data.mapping.asDbModel
import app.campfire.network.models.ServerSettings
import app.campfire.network.models.User
import app.cash.sqldelight.async.coroutines.awaitAsList
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.withContext

@ExistingUser
@ContributesBinding(AppScope::class)
@Inject
class ExistingUserStorageStrategy(
  private val db: CampfireDatabase,
  private val dispatcherProvider: DispatcherProvider,
) : UserStorageStrategy {

  override suspend fun store(
    serverName: String,
    serverUrl: String,
    serverSettings: ServerSettings,
    user: User,
    userDefaultLibraryId: String,
  ) = withContext(dispatcherProvider.databaseWrite) {
    db.transaction {
      // Update Server/Settings
      db.serversQueries.update(
        name = serverName,
        scannerFindCovers = serverSettings.scannerFindCovers,
        scannerCoverProvider = serverSettings.scannerCoverProvider,
        scannerParseSubtitle = serverSettings.scannerParseSubtitle,
        scannerPreferMatchedMetadata = serverSettings.scannerPreferMatchedMetadata,
        scannerDisableWatcher = serverSettings.scannerDisableWatcher,
        storeCoverWithItem = serverSettings.storeCoverWithItem,
        storeMetadataWithItem = serverSettings.storeMetadataWithItem,
        metadataFileFormat = serverSettings.metadataFileFormat,
        rateLimitLoginRequests = serverSettings.rateLimitLoginRequests,
        rateLimitLoginWindow = serverSettings.rateLimitLoginWindow,
        backupSchedule = serverSettings.backupSchedule,
        backupsToKeep = serverSettings.backupsToKeep,
        maxBackupSize = serverSettings.maxBackupSize,
        loggerDailyLogsToKeep = serverSettings.loggerDailyLogsToKeep,
        loggerScannerLogsToKeep = serverSettings.loggerScannerLogsToKeep,
        homeBookshelfView = serverSettings.homeBookshelfView,
        bookshelfView = serverSettings.bookshelfView,
        sortingIgnorePrefix = serverSettings.sortingIgnorePrefix,
        sortingPrefixes = serverSettings.sortingPrefixes,
        chromecastEnabled = serverSettings.chromecastEnabled,
        dateFormat = serverSettings.dateFormat,
        timeFormat = serverSettings.timeFormat,
        language = serverSettings.language,
        logLevel = serverSettings.logLevel,
        version = serverSettings.version,
        userId = user.id,
      )

      // Update User
      db.usersQueries.update(
        id = user.id,
        name = user.username,
        type = app.campfire.core.model.User.Type.from(user.type),
        seriesHideFromContinueListening = user.seriesHideFromContinueListening,
        isActive = user.isActive,
        isLocked = user.isLocked,
        lastSeen = user.lastSeen,
        createdAt = user.createdAt,
        permission_download = user.permissions.download,
        permission_update = user.permissions.update,
        permission_delete = user.permissions.delete,
        permission_upload = user.permissions.upload,
        permission_accessAllLibraries = user.permissions.accessAllLibraries,
        permission_accessAllTags = user.permissions.accessAllTags,
        permission_accessExplicitContent = user.permissions.accessExplicitContent,
        librariesAccessible = user.librariesAccessible,
        itemTagsAccessible = user.itemTagsAccessible ?: emptyList(),
      )

      // Insert User MediaProgress. Signing in again mustn't cost the listening this device hasn't
      // uploaded yet (it was signed out mid-playback, say), so a stored row that is fresher than
      // the server's stays, the same last-write-wins rule every other progress write applies.
      val storedProgress = db.mediaProgressQueries.selectForUser(user.id)
        .awaitAsList()
        .associateBy { it.libraryItemId to it.episodeId }
      user.mediaProgress.forEach { progress ->
        val incoming = progress.asDbModel()
        val stored = storedProgress[incoming.libraryItemId to incoming.episodeId]
        if (stored == null || stored.lastUpdate <= incoming.lastUpdate) {
          db.mediaProgressQueries.insert(incoming)
        }
      }

      // Insert User Bookmarks
      user.bookmarks.forEach { bookmark ->
        db.bookmarksQueries.insert(bookmark.asDbModel(user.id))
      }
    }
  }
}
