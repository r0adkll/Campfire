// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.settings.api

import kotlin.time.Duration
import kotlinx.coroutines.flow.StateFlow

interface DevSettings {

  /**
   * Whether or not the developer mode has been enabled
   */
  var developerModeEnabled: Boolean

  fun observeDeveloperMode(): StateFlow<Boolean>

  /**
   * The minimum amount of time that a session can be re-used instead of generating a new
   * one. [Duration.ZERO] will result in a new session everytime.
   * Default: `10 minutes`
   */
  var sessionAge: Duration

  fun observeSessionAge(): StateFlow<Duration>

  /**
   * Minimum item duration for the AUTO streaming method to pick an HLS transcode session for
   * a single-file streamed book. Tunable while the heuristic is calibrated against real
   * servers. Default: `8 hours`
   */
  var hlsLargeItemThreshold: Duration

  fun observeHlsLargeItemThreshold(): StateFlow<Duration>

  /**
   * Whether Campfire adapts to an unreachable server: failing requests fast instead of waiting
   * out connect timeouts, retrying at growing intervals, and slowing the socket's reconnect loop.
   * Turning it off restores plain network behavior for debugging.
   * Default: `true`
   */
  var adaptToUnreachableServer: Boolean

  fun observeAdaptToUnreachableServer(): StateFlow<Boolean>

  /**
   * Debug-build only: when `true`, Low-power playback (audio offload) stays on at speeds below 1x,
   * where it's normally turned off because playback can get stuck (androidx/media#3656). For
   * testing whether a Media3 or device update fixes that.
   * Default: `false`
   */
  var offloadSlowSpeeds: Boolean

  fun observeOffloadSlowSpeeds(): StateFlow<Boolean>

  /**
   * Observe the set of package names that have triggered skip-next / skip-previous media button
   * events on Android. Used by developer settings to surface unknown Bluetooth / remote control
   * package names so we can add them to our interception allow-list.
   */
  fun observeMediaButtonPackages(): StateFlow<Set<String>>

  /**
   * Record that a skip-next / skip-previous media button event was received from the given
   * [packageName]. Safe to call repeatedly with the same value; the stored set is deduplicated.
   */
  fun recordMediaButtonPackage(packageName: String)

  /**
   * Clear all recorded media button package names.
   */
  fun clearMediaButtonPackages()

  /**
   * Debug-build only: when `true`, the fake app update source reports a faked
   * available release to test the update widget and details sheet.
   */
  var fakeAppUpdateAvailable: Boolean

  fun observeFakeAppUpdateAvailable(): StateFlow<Boolean>

  /**
   * Debug-build only: when `true`, simulated update downloads fail partway through
   * to test the failure/retry UX.
   */
  var fakeAppUpdateFailDownload: Boolean

  fun observeFakeAppUpdateFailDownload(): StateFlow<Boolean>
}
