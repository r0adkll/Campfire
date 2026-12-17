// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.audioplayer.ui.cast

import androidx.compose.runtime.staticCompositionLocalOf

/** The platform's own picker of where audio plays, which takes the place of the cast devices. */
interface AudioRoutePicker {
  val label: String

  fun show()
}

/** Null where the platform has no such picker, which is everywhere but iOS. */
val LocalAudioRoutePicker = staticCompositionLocalOf<AudioRoutePicker?> { null }
