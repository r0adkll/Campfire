// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.network.reachability

import kotlinx.coroutines.flow.Flow

/**
 * Which address the signed-in user's server is reached at. With a local address set for the account,
 * that's the local address whenever it answers on the current network, else the sign-in address.
 *
 * The HTTP clients apply this to every request themselves; this is for connections made outside
 * them, like the socket.
 */
interface ServerRoute {

  /**
   * The base URL to connect to for the session user's server at [serverUrl], re-emitting when it
   * changes: on joining another network, or when the local address is edited.
   */
  fun observeBaseUrl(serverUrl: String): Flow<String>
}
