// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets.snapshot

/**
 * Asks the system to draw the widgets again from the latest snapshot. WidgetKit can only be
 * reached from Swift, so the app target supplies this.
 */
interface WidgetTimelines {
  fun reload()
}
