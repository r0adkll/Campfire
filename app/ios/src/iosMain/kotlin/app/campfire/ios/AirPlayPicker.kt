// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ios

import app.campfire.audioplayer.ui.cast.AudioRoutePicker
import kotlinx.cinterop.readValue
import platform.AVKit.AVRoutePickerView
import platform.CoreGraphics.CGRectZero
import platform.UIKit.UIButton
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIView

/**
 * Opens the system's AirPlay picker over [root]. The picker only opens from a button of its own, so
 * this keeps one out of sight and presses it.
 */
internal class AirPlayPicker(private val root: UIView) : AudioRoutePicker {
  private val pickerView by lazy {
    AVRoutePickerView(frame = CGRectZero.readValue()).apply {
      prioritizesVideoDevices = false
      setHidden(true)
    }
  }

  override val label: String = "AirPlay"

  override fun show() {
    if (pickerView.superview == null) root.addSubview(pickerView)
    pickerView.subviews
      .filterIsInstance<UIButton>()
      .firstOrNull()
      ?.sendActionsForControlEvents(UIControlEventTouchUpInside)
  }
}
