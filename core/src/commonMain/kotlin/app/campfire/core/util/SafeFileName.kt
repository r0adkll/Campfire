// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.core.util

/**
 * Characters allowed in a single filename or URL path segment derived from server data. Excludes
 * separators, `.`/`..`, control characters, whitespace and percent-encoding so a value can neither
 * escape its directory nor inject extra URL path segments.
 */
private val SAFE_SEGMENT = Regex("[A-Za-z0-9_-]+")

/** Whether [value] is a non-empty single safe path/URL segment. */
fun isSafeFileNameSegment(value: String): Boolean = SAFE_SEGMENT.matches(value)

/** Requires [value] to be a single safe path/URL segment, or throws [IllegalArgumentException]. */
fun requireSafeFileNameSegment(value: String, description: String = "value"): String {
  require(isSafeFileNameSegment(value)) {
    "Invalid $description: expected only letters, digits, '_' or '-'"
  }
  return value
}
