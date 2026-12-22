// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.ui.settings

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class LocalServerAddressTest {

  @Test
  fun `an address without a scheme becomes plain http`() {
    assertThat(normalizeLocalServerUrl(" 192.168.1.10:13378/ ")).isEqualTo("http://192.168.1.10:13378")
    assertThat(normalizeLocalServerUrl("https://abs.lan")).isEqualTo("https://abs.lan")
    assertThat(normalizeLocalServerUrl("HTTP://abs.lan")).isEqualTo("http://abs.lan")
  }

  @Test
  fun `a blank address clears it`() {
    assertThat(normalizeLocalServerUrl("   ")).isNull()
    assertThat(validateLocalServerUrl("", SERVER)).isNull()
  }

  @Test
  fun `ordinary local addresses are accepted`() {
    assertThat(validateLocalServerUrl("192.168.1.10:13378", SERVER)).isNull()
    assertThat(validateLocalServerUrl("http://nas.local/audiobookshelf", SERVER)).isNull()
    assertThat(validateLocalServerUrl("http://[fd00::10]:13378", SERVER)).isNull()
  }

  @Test
  fun `malformed addresses are rejected`() {
    assertThat(validateLocalServerUrl("http://", SERVER)).isEqualTo(LocalAddressError.Invalid)
    assertThat(validateLocalServerUrl("192.168.1.10:99999", SERVER)).isEqualTo(LocalAddressError.Invalid)
    assertThat(validateLocalServerUrl("192.168.1.10:abc", SERVER)).isEqualTo(LocalAddressError.Invalid)
    assertThat(validateLocalServerUrl("my server", SERVER)).isEqualTo(LocalAddressError.Invalid)
  }

  @Test
  fun `the sign-in address itself is rejected`() {
    assertThat(validateLocalServerUrl("https://abs.example.com/", SERVER)).isEqualTo(LocalAddressError.SameAsServer)
  }

  private companion object {
    const val SERVER = "https://abs.example.com"
  }
}
