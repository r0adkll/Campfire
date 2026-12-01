// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.management.ui.editor

import androidx.compose.runtime.compositionLocalOf

/**
 * The width over the height of the edited book's covers, as its library's settings shape them, so
 * every cover the editor shows, found or chosen, is seen the way the library will show it. Sheets
 * the editor opens are composed elsewhere, so they provide it again.
 */
internal val LocalEditorCoverAspectRatio = compositionLocalOf { 1f }
