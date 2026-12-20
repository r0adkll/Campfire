// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.widgets.snapshot

import app.campfire.core.navigation.DeepLink
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

class WidgetSnapshotTest {

  @Test
  fun `a signed out snapshot has nothing playing`() {
    val json = Json.parseToJsonElement(WidgetSnapshot(signedIn = false).toJson()).jsonObject

    assertThat(json.getValue("version").jsonPrimitive.int).isEqualTo(WidgetSnapshot.VERSION)
    assertThat(json.getValue("signedIn").jsonPrimitive.boolean).isFalse()
    assertThat(json["nowPlaying"]).isNull()
  }

  @Test
  fun `what is playing is written with fractional seconds`() {
    val snapshot = WidgetSnapshot(
      signedIn = true,
      nowPlaying = WidgetNowPlaying(
        itemId = "item-1",
        title = "Chapter \"Two\"",
        bookTitle = "A Book",
        author = null,
        coverFile = "cover-item-1",
        status = WidgetPlaybackStatus.Playing,
        position = 90.5.seconds,
        duration = 40.minutes,
        speed = 1.5f,
        anchorEpochMillis = 1_700_000_000_000,
        bookProgress = 0.25f,
        rewindSeconds = 10,
        forwardSeconds = 30,
      ),
    )

    val json = Json.parseToJsonElement(snapshot.toJson()).jsonObject
    val playing = json.getValue("nowPlaying").jsonObject

    assertThat(json.getValue("signedIn").jsonPrimitive.boolean).isTrue()
    assertThat(playing.getValue("title").jsonPrimitive.content).isEqualTo("Chapter \"Two\"")
    assertThat(playing["author"]).isNull()
    assertThat(playing.getValue("coverFile").jsonPrimitive.content).isEqualTo("cover-item-1")
    assertThat(playing.getValue("status").jsonPrimitive.content).isEqualTo("playing")
    assertThat(playing.getValue("positionSeconds").jsonPrimitive.double).isEqualTo(90.5)
    assertThat(playing.getValue("durationSeconds").jsonPrimitive.double).isEqualTo(2400.0)
    assertThat(playing.getValue("anchorEpochMillis").jsonPrimitive.long).isEqualTo(1_700_000_000_000)
    assertThat(playing.getValue("forwardSeconds").jsonPrimitive.int).isEqualTo(30)
  }

  @Test
  fun `playback that follows the clock is not a jump`() {
    val drift = PlaybackDrift()

    assertThat(drift.jumped(10.seconds, atMillis = 0, playing = true, speed = 2f)).isFalse()
    // Half a second at double speed
    assertThat(drift.jumped(11.seconds, atMillis = 500, playing = true, speed = 2f)).isFalse()
    assertThat(drift.jumped(12.seconds, atMillis = 1000, playing = true, speed = 2f)).isFalse()
  }

  @Test
  fun `a skip while playing is a jump`() {
    val drift = PlaybackDrift()
    drift.jumped(10.seconds, atMillis = 0, playing = true, speed = 1f)

    assertThat(drift.jumped(40.5.seconds, atMillis = 500, playing = true, speed = 1f)).isTrue()
    // And playback carries on from there
    assertThat(drift.jumped(41.seconds, atMillis = 1000, playing = true, speed = 1f)).isFalse()
  }

  @Test
  fun `a paused player is only expected to stay put`() {
    val drift = PlaybackDrift()
    drift.jumped(10.seconds, atMillis = 0, playing = false, speed = 1f)

    assertThat(drift.jumped(10.seconds, atMillis = 60_000, playing = false, speed = 1f)).isFalse()
    assertThat(drift.jumped(0.seconds, atMillis = 61_000, playing = false, speed = 1f)).isTrue()
  }

  @Test
  fun `widget links open the player or an item`() {
    assertThat(WidgetLinks.parse("campfire://player", nonce = 7)).isEqualTo(DeepLink.ExpandPlayer(7))
    assertThat(WidgetLinks.parse("campfire://item/abc-123", nonce = 8)).isEqualTo(DeepLink.ItemDetail("abc-123", 8))
    assertThat(WidgetLinks.parse("campfire://item/", nonce = 9)).isNull()
    assertThat(WidgetLinks.parse("campfire://elsewhere", nonce = 9)).isNull()
    assertThat(WidgetLinks.parse("https://example.com/player", nonce = 9)).isNull()
  }
}
