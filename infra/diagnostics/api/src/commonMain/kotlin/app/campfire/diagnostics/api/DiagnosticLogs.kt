// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.api

import kotlinx.coroutines.flow.StateFlow

/**
 * The log file Campfire keeps on this device once the user asks for it. Off until then: nothing
 * is collected, and nothing ever leaves the device unless the user exports a report.
 */
interface DiagnosticLogs {

  /** False where this platform keeps no log file yet; everything else here is then inert. */
  val isSupported: Boolean

  /** Debug builds collect regardless, and [setEnabled] does nothing. */
  val alwaysOn: Boolean

  /**
   * Whether server addresses and credentials are scrubbed from the logs as they are written.
   * False only in debug builds, whose logs must not be shared publicly.
   */
  val redacted: Boolean

  /** The most the logs will ever take up on disk: older lines roll away past this. */
  val maxSizeBytes: Long

  /** Whether logs are being collected. */
  val enabled: StateFlow<Boolean>

  /** Starts or stops collecting. Stopping keeps what was already collected. */
  suspend fun setEnabled(enabled: Boolean)

  /** How much the collected logs take up on disk. */
  suspend fun sizeBytes(): Long

  /** Deletes what was collected. Collection carries on if it is on. */
  suspend fun delete()
}
