// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.common.compose.layout

/**
 * Whether this device navigates with the collapsible wide rail once its window is wide enough:
 * desktop always, and iPad where iOS draws its own bars as glass. Everything else keeps the
 * compact rail.
 */
expect val platformUsesWideRail: Boolean

/**
 * Whether the wide rail starts at the Medium breakpoint instead of Expanded, as it does on iPad,
 * where it floats over the content and stays collapsed in windows that narrow.
 */
expect val platformUsesWideRailFromMedium: Boolean
