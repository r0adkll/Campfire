// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.settings

import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job

class OffloadSlowSpeedsSettingTest {

  private val settingsScope = CoroutineScope(Dispatchers.Unconfined + Job())

  @Test
  fun `offloading slow speeds defaults to off and persists when turned on`() {
    val storage = MapSettings()
    val settings = DevSettingsImpl(storage, settingsScope)
    assertThat(settings.offloadSlowSpeeds).isFalse()

    settings.offloadSlowSpeeds = true

    assertThat(DevSettingsImpl(storage, settingsScope).offloadSlowSpeeds).isTrue()
    assertThat(settings.observeOffloadSlowSpeeds().value).isTrue()
  }
}
