// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.core.logging

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

typealias Extras = Map<String, String>

class Heartwood private constructor() {

  interface Bark {
    fun log(priority: LogPriority, tag: String?, extras: Extras?, message: () -> String)
  }

  @OptIn(ExperimentalAtomicApi::class)
  companion object : Bark {
    // Replaced whole on every change, never mutated: a bark can be grown or shrunk at any time
    // (the log file is switched on and off in settings) while other threads are mid-log.
    private val barks = AtomicReference<List<Bark>>(emptyList())

    fun grow(bark: Bark) = update { it + bark }

    fun shrink(bark: Bark) = update { it - bark }

    private inline fun update(change: (List<Bark>) -> List<Bark>) {
      while (true) {
        val current = barks.load()
        if (barks.compareAndSet(current, change(current))) return
      }
    }

    override fun log(priority: LogPriority, tag: String?, extras: Extras?, message: () -> String) =
      log(priority, tag, extras, message, throwable = null)

    fun log(
      priority: LogPriority,
      tag: String?,
      extras: Extras?,
      message: () -> String,
      throwable: Throwable?,
    ) {
      // Lazy, so a line every bark drops is never built, and built once, so barks share one
      // message, stacktrace and redaction pass. Unsynchronized because barks run on this thread.
      val full by lazy(LazyThreadSafetyMode.NONE) { messageWithStacktrace(throwable, message()) }
      barks.load().forEach { it.log(priority, tag, extras) { full } }
    }
  }
}

enum class LogPriority(val priority: Int, val short: String) {
  VERBOSE(2, "V"),
  DEBUG(3, "D"),
  INFO(4, "I"),
  WARN(5, "W"),
  ERROR(6, "E"),
}

/**
 * Bark out a message into the world for all to hear.
 */
fun Any.bark(
  priority: LogPriority = LogPriority.DEBUG,
  /**
   * If provided, the log will use this tag instead of the simple class name of `this` at the call
   * site.
   */
  tag: String? = null,
  throwable: Throwable? = null,
  extras: Extras? = null,
  message: () -> String,
) {
  val tagOrCaller = tag ?: outerClassSimpleNameInternalOnlyDoNotUseKThxBye()
  Heartwood.log(priority, tagOrCaller, extras, message, throwable)
}

/**
 * An overload for logging that does not capture the calling code as tag. This should only
 * be used in standalone functions where there is no `this`.
 * @see logcat above
 */
fun bark(
  tag: String,
  priority: LogPriority = LogPriority.DEBUG,
  throwable: Throwable? = null,
  extras: Extras? = null,
  message: () -> String,
) {
  Heartwood.log(priority, tag, extras, message, throwable)
}

fun messageWithStacktrace(t: Throwable?, msg: String): String {
  var message = msg
  if (t != null) {
    message += "\n${t.stackTraceToString()}"
  }
  // Throwable messages (Ktor, ExoPlayer, etc.) routinely embed the user's server URL,
  // and on release builds this string becomes a Crashlytics breadcrumb.
  return LogRedaction.redact(message)
}

@PublishedApi
internal fun Any.outerClassSimpleNameInternalOnlyDoNotUseKThxBye(): String? {
  val fullClassName = this::class.qualifiedName ?: return null
  val outerClassName = fullClassName.substringBefore('$')
  val simplerOuterClassName = outerClassName.substringAfterLast('.')
  return if (simplerOuterClassName.isEmpty()) {
    fullClassName
  } else {
    simplerOuterClassName.removeSuffix("Kt")
  }
}
