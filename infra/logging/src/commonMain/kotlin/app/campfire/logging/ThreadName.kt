// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.logging

/** The name of the thread logging a line, captured on the caller's thread. */
internal expect fun currentThreadName(): String
