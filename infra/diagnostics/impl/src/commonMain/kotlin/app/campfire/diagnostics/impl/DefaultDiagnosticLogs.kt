// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.diagnostics.impl

import app.campfire.core.coroutines.DispatcherProvider
import app.campfire.core.di.AppScope
import app.campfire.core.logging.LogRedaction
import app.campfire.diagnostics.api.DiagnosticLogs
import app.campfire.logging.FileBark
import app.campfire.logging.FileLogging
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** [DiagnosticLogs] over the app's [FileLogging], with its file work moved off the caller's thread. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class DefaultDiagnosticLogs(
  private val fileLogging: FileLogging,
  private val dispatchers: DispatcherProvider,
) : DiagnosticLogs {

  override val isSupported: Boolean = true

  override val alwaysOn: Boolean get() = fileLogging.alwaysOn

  override val redacted: Boolean get() = LogRedaction.enabled

  override val maxSizeBytes: Long = FileBark.DEFAULT_MAX_FILE_BYTES * (FileBark.DEFAULT_MAX_ARCHIVES + 1)

  override val enabled: StateFlow<Boolean> get() = fileLogging.enabled

  override suspend fun setEnabled(enabled: Boolean) = withContext(dispatchers.io) {
    fileLogging.setEnabled(enabled)
  }

  override suspend fun sizeBytes(): Long = withContext(dispatchers.io) {
    fileLogging.flush()
    fileLogging.sizeBytes()
  }

  override suspend fun delete() = withContext(dispatchers.io) {
    fileLogging.clear()
  }
}
