// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets.snapshot

import kotlin.time.Duration
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Everything a system widget shows, as the app last knew it. Where widgets run outside the app
 * (iOS), the app writes this where they can read it; the Swift side decodes the same shape
 * (`WidgetSnapshot.swift`), so a change here is a change there.
 */
data class WidgetSnapshot(
  val signedIn: Boolean,
  val nowPlaying: WidgetNowPlaying? = null,
) {

  fun toJson(): String = buildJsonObject {
    put("version", VERSION)
    put("signedIn", signedIn)
    nowPlaying?.let { playing ->
      putJsonObject("nowPlaying") {
        put("itemId", playing.itemId)
        put("title", playing.title)
        put("bookTitle", playing.bookTitle)
        playing.author?.let { put("author", it) }
        playing.coverFile?.let { put("coverFile", it) }
        put("status", playing.status.key)
        put("positionSeconds", playing.position.inWholeMilliseconds / 1000.0)
        put("durationSeconds", playing.duration.inWholeMilliseconds / 1000.0)
        put("speed", playing.speed)
        put("anchorEpochMillis", playing.anchorEpochMillis)
        put("bookProgress", playing.bookProgress)
        put("rewindSeconds", playing.rewindSeconds)
        put("forwardSeconds", playing.forwardSeconds)
      }
    }
  }.toString()

  companion object {
    /** Raised when a widget built for the old shape couldn't make sense of the new one. */
    const val VERSION = 1
  }
}

/**
 * The book or episode in the player.
 *
 * A widget can't be told about every second that passes, so while [status] is
 * [WidgetPlaybackStatus.Playing] it works the position out for itself: [position] was true at
 * [anchorEpochMillis], and moves at [speed] from there.
 */
data class WidgetNowPlaying(
  val itemId: String,
  /** The chapter or episode. */
  val title: String,
  val bookTitle: String,
  val author: String?,
  /** The cover's file name beside the snapshot, or null when there is none to show. */
  val coverFile: String?,
  val status: WidgetPlaybackStatus,
  /** Into the chapter. */
  val position: Duration,
  /** Of the chapter. */
  val duration: Duration,
  val speed: Float,
  val anchorEpochMillis: Long,
  /** How far through the whole book, from 0 to 1. */
  val bookProgress: Float,
  val rewindSeconds: Int,
  val forwardSeconds: Int,
)

enum class WidgetPlaybackStatus(val key: String) {
  Playing("playing"),
  Paused("paused"),

  /** Preparing or buffering: the position isn't moving, and the controls can't be used yet. */
  Loading("loading"),
}
