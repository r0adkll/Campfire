// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.account.storage

import app.campfire.common.test.coroutines.asTestDispatcherProvider
import app.campfire.core.logging.LogRedaction
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class SettingsLocalServerUrlsTest {

  @Test
  fun `a stored address survives a fresh instance`() = runTest {
    val settings = MapSettings()
    SettingsLocalServerUrls(settings, asTestDispatcherProvider()).set(USER, "  http://192.168.1.10:13378 ")

    val reloaded = SettingsLocalServerUrls(settings, asTestDispatcherProvider())

    assertThat(reloaded.get(USER)).isEqualTo("http://192.168.1.10:13378")
  }

  @Test
  fun `a blank address removes it`() = runTest {
    val settings = MapSettings()
    val urls = SettingsLocalServerUrls(settings, asTestDispatcherProvider())
    urls.set(USER, "http://192.168.1.10:13378")

    urls.set(USER, "   ")

    assertThat(urls.get(USER)).isNull()
    assertThat(SettingsLocalServerUrls(settings, asTestDispatcherProvider()).get(USER)).isNull()
  }

  @Test
  fun `observers see each change for their user only`() = runTest {
    val urls = SettingsLocalServerUrls(MapSettings(), asTestDispatcherProvider())

    urls.observe(USER).test {
      assertThat(awaitItem()).isNull()

      urls.set(USER, "http://192.168.1.10:13378")
      assertThat(awaitItem()).isEqualTo("http://192.168.1.10:13378")

      urls.set("someone-else", "http://10.0.0.2:13378")
      expectNoEvents()

      urls.set(USER, null)
      assertThat(awaitItem()).isNull()
    }
  }

  @Test
  fun `the address is redacted from logs`() = runTest {
    LogRedaction.enabled = true
    LogRedaction.clear()
    try {
      SettingsLocalServerUrls(MapSettings(), asTestDispatcherProvider()).set(USER, "http://192.168.1.10:13378")

      val result = LogRedaction.redact("java.net.ConnectException: failed to connect to 192.168.1.10")

      assertThat(result).doesNotContain("192.168.1.10")
    } finally {
      LogRedaction.clear()
    }
  }

  private companion object {
    const val USER = "user-id"
  }
}
