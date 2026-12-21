// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.account.api

import app.campfire.core.model.UserId
import kotlinx.coroutines.flow.Flow

/**
 * A second address for an account's server that only works on the home network, such as
 * `http://192.168.1.10:13378` for a server whose sign-in address goes through a reverse proxy on the
 * internet. While the device can reach it, requests go there instead of out and back in through the
 * proxy; everywhere else the sign-in address is used as before.
 */
interface LocalServerUrls {

  /** The local address set for [userId], or null when there's none. */
  suspend fun get(userId: UserId): String?

  /** Sets the local address for [userId]; null or blank removes it. */
  suspend fun set(userId: UserId, url: String?)

  /** The local address for [userId], re-emitting whenever it changes. */
  fun observe(userId: UserId): Flow<String?>
}
