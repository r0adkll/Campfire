// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.settings

/** Why a local server address can't be saved. */
internal enum class LocalAddressError {
  /** Not something a request could be sent to, such as a bare scheme or text with spaces. */
  Invalid,

  /** The sign-in address itself, which would change nothing. */
  SameAsServer,
}

/**
 * The address to store for [input], with `http://` added when no scheme was typed (Audiobookshelf
 * serves plain http on a home network) and any trailing slash dropped. Blank input clears it.
 */
internal fun normalizeLocalServerUrl(input: String): String? {
  val trimmed = input.trim()
  val scheme = SCHEMES.firstOrNull { trimmed.startsWith(it, ignoreCase = true) }
  val rest = trimmed.substring(scheme?.length ?: 0).trimEnd('/')
  if (scheme == null && rest.isEmpty()) return null
  return (scheme ?: "http://") + rest
}

/** Validates a local server address before it's stored; blank input (clearing it) is always fine. */
internal fun validateLocalServerUrl(input: String, serverUrl: String?): LocalAddressError? {
  val url = normalizeLocalServerUrl(input) ?: return null
  if (url.any { it.isWhitespace() }) return LocalAddressError.Invalid

  val authority = url.substringAfter("://").substringBefore('/').substringBefore('?')
  val (host, port) = when {
    // [fd00::10]:13378
    authority.startsWith('[') -> authority.substringBefore(']').removePrefix("[") to
      authority.substringAfter(']', "").removePrefix(":")
    authority.count { it == ':' } == 1 -> authority.substringBefore(':') to authority.substringAfter(':')
    else -> authority to ""
  }
  return when {
    host.isEmpty() -> LocalAddressError.Invalid
    port.isNotEmpty() && port.toIntOrNull() !in 1..65535 -> LocalAddressError.Invalid
    serverUrl != null && url.equals(serverUrl.trim().trimEnd('/'), ignoreCase = true) -> LocalAddressError.SameAsServer
    else -> null
  }
}

private val SCHEMES = listOf("http://", "https://")
