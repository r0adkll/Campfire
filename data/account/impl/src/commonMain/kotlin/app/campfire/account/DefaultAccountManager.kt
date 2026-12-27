// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.account

import app.campfire.account.api.AbsToken
import app.campfire.account.api.AccountManager
import app.campfire.account.api.LocalServerUrls
import app.campfire.account.api.ServerRepository
import app.campfire.account.api.UserSessionManager
import app.campfire.account.api.di.UserGraphManager
import app.campfire.account.backup.AccountBackups
import app.campfire.account.server.LogoutUseCase
import app.campfire.account.storage.ExtraHeaderStorage
import app.campfire.account.storage.TokenStorage
import app.campfire.core.di.AppScope
import app.campfire.core.di.qualifier.ForScope
import app.campfire.core.logging.LogPriority
import app.campfire.core.logging.bark
import app.campfire.core.model.Server
import app.campfire.core.model.User
import app.campfire.core.model.UserId
import app.campfire.core.session.UserSession
import app.campfire.core.session.userId
import app.campfire.core.toast.GlobalToaster
import app.campfire.core.toast.Toast
import app.campfire.settings.api.DeviceSettings
import app.campfire.settings.api.UserSettingsStore
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@ContributesBinding(AppScope::class)
@Inject
class DefaultAccountManager(
  private val deviceSettings: DeviceSettings,
  private val userSessionManager: UserSessionManager,
  private val tokenStorage: TokenStorage,
  private val extraHeaderStorage: ExtraHeaderStorage,
  private val localServerUrls: LocalServerUrls,
  private val logoutUseCase: LogoutUseCase,
  private val serverRepository: ServerRepository,
  private val userGraphManager: UserGraphManager,
  private val accountBackups: AccountBackups,
  private val userSettingsStore: UserSettingsStore,
  @ForScope(AppScope::class) val applicationScope: CoroutineScope,
) : AccountManager {

  // Since these operations are often started from Ui's and their coroutine scope, the act of
  // changing the user session will cause the entire view composition to reset and cancel all those
  // scopes. So we need to make sure this work is performed on the application scope.
  private val accountManagerCoroutineContext = applicationScope.coroutineContext +
    CoroutineExceptionHandler { context, throwable ->
      bark(LogPriority.ERROR, throwable = throwable) { "Coroutine Exception in AccountManager" }
    }

  override suspend fun addAccount(
    serverUrl: String,
    accessToken: String,
    refreshToken: String?,
    extraHeaders: Map<String, String>?,
    user: User,
    activate: Boolean,
  ) = withContext(accountManagerCoroutineContext) {
    // Store the access token
    tokenStorage.put(user.id, AbsToken(accessToken, refreshToken))

    // Store the extra headers, if any
    extraHeaders?.let { headers ->
      extraHeaderStorage.put(user.id, headers)
    }

    accountBackups.backUp(user.id)

    // Switch the session over
    if (activate) {
      changeSession {
        UserSession.LoggedIn(user)
      }
    }
  }

  override suspend fun invalidateAccount(user: User) {
    // Invalidate token storage
    tokenStorage.remove(user.id)
    applicationScope.launch { accountBackups.forget(user.id) }

    // Notify user using the global toaster
    GlobalToaster.show(
      message = "'${user.name}' was logged out and requires reauthentication.",
      duration = Toast.Duration.LONG,
    )

    // Check for other accounts, if they are valid, switch to them
    // Otherwise, switch to re-auth session
    changeSession {
      val allAccounts = serverRepository.getAllServers()
      val remainingAccounts = allAccounts.filter { it.user.id != user.id }
      val currentAccount = allAccounts.firstOrNull { it.user.id == user.id }

      if (remainingAccounts.isEmpty()) {
        currentAccount?.let { server ->
          UserSession.NeedsAuthentication(server)
        } ?: UserSession.LoggedOut
      } else {
        val newAccount = remainingAccounts.firstOrNull { account ->
          tokenStorage.get(account.user.id) != null
        }
        newAccount?.let { server ->
          UserSession.LoggedIn(server.user)
        } ?: currentAccount?.let { server ->
          UserSession.NeedsAuthentication(server)
        } ?: UserSession.LoggedOut
      }
    }
  }

  override suspend fun switchAccount(user: User) = withContext(accountManagerCoroutineContext) {
    // If we are switching to the account that's already signed in, just ignore the action. The
    // stored current user doesn't answer that: it also names an account waiting to sign in again.
    if (user.id == userSessionManager.current.userId) return@withContext

    // Validate that we have a stored token for this user
    checkNotNull(tokenStorage.get(user.id)) { "There is no account for ${user.name}" }

    changeSession {
      // Create the new user session
      UserSession.LoggedIn(user)
    }
  }

  override suspend fun logout(server: Server) = withContext(accountManagerCoroutineContext) {
    val isCurrent = deviceSettings.currentUserId == server.user.id
    if (isCurrent) {
      // Delete the account between tearing down its session and publishing the next one. While
      // it's being deleted the UI sits in the loading state, so nothing is on screen to watch its
      // data disappear, and whatever the next session shows (Welcome restores kept accounts as
      // soon as it appears) never sees an account that is only half gone.
      changeSession(beforeCreate = { removeAccount(server) }) {
        val remainingAccounts = serverRepository.getAllServers()
          .filter { it.user.id != server.user.id }

        if (remainingAccounts.isEmpty()) {
          // No more account put app into logged out state
          UserSession.LoggedOut
        } else {
          // Only an account that still has its token can be signed in. One that lost it (it was
          // invalidated earlier) has to sign in again, or it would sit signed in with no token.
          val newAccount = remainingAccounts.firstOrNull { account ->
            tokenStorage.get(account.user.id) != null
          }
          newAccount?.let { UserSession.LoggedIn(it.user) }
            ?: UserSession.NeedsAuthentication(remainingAccounts.first())
        }
      }
    } else {
      removeAccount(server)
    }
  }

  private suspend fun removeAccount(server: Server) {
    // Delete the accounts token / data
    tokenStorage.remove(server.user.id)
    extraHeaderStorage.remove(server.user.id)
    localServerUrls.set(server.user.id, null)
    accountBackups.forget(server.user.id)
    userSettingsStore.clear(server.user.id)

    // Delete the accounts data
    logoutUseCase.execute(server)
  }

  override suspend fun getToken(userId: UserId): AbsToken? {
    return tokenStorage.get(userId)
  }

  override suspend fun updateToken(userId: UserId, newToken: AbsToken) {
    tokenStorage.put(userId, newToken)
    // Refresh tokens are single use, so the backup is stale from here on. Don't hold up the
    // request waiting on the refresh, though.
    applicationScope.launch { accountBackups.backUp(userId) }
  }

  override suspend fun getExtraHeaders(userId: UserId): Map<String, String>? {
    return extraHeaderStorage.get(userId)
  }

  override suspend fun setExtraHeaders(userId: UserId, headers: Map<String, String>) {
    if (headers.isEmpty()) {
      extraHeaderStorage.remove(userId)
    } else {
      extraHeaderStorage.put(userId, headers)
    }
    applicationScope.launch { accountBackups.backUp(userId) }
  }

  override fun observeExtraHeaders(userId: UserId): Flow<Map<String, String>> =
    extraHeaderStorage.observe(userId)

  private suspend inline fun changeSession(block: suspend () -> UserSession) =
    changeSession(beforeCreate = {}, block = block)

  /**
   * Switches to the session [block] picks. [beforeCreate] runs once the current session's graph is
   * gone and before the next one exists, for work neither session should witness.
   */
  private suspend inline fun changeSession(
    beforeCreate: suspend () -> Unit,
    block: suspend () -> UserSession,
  ) {
    // Force the UI into a loading state, making sure to pull all usages of the current graph
    // out of composition.
    userSessionManager.current = UserSession.Loading

    // Create the new session
    val newSession = block()

    // Re-create the UserScope/UserComponent
    userGraphManager.destroy()
    beforeCreate()
    userGraphManager.create(newSession)

    // Update persisted settings and observers
    // An account waiting to sign in again stays the current one, so the next launch asks for
    // that sign-in instead of starting over from the welcome screen.
    deviceSettings.currentUserId = when (newSession) {
      is UserSession.LoggedIn -> newSession.user.id
      is UserSession.NeedsAuthentication -> newSession.server.user.id
      UserSession.LoggedOut, UserSession.Loading -> null
    }
    userSessionManager.current = newSession
  }
}
