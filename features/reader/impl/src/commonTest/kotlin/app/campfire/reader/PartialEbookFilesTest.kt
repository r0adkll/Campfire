// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.reader

import app.campfire.reader.EbookFilesFixture.Companion.BOOK
import app.campfire.reader.EbookFilesFixture.Companion.ITEM
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/** What [EbookFiles] makes of the `.part` file an interrupted download leaves behind. */
class PartialEbookFilesTest {

  private val fixture = EbookFilesFixture()

  @AfterTest
  fun cleanUp() = fixture.cleanUp()

  private fun write(file: Path) {
    SystemFileSystem.createDirectories(file.parent!!)
    SystemFileSystem.sink(file).buffered().use { it.write(BOOK) }
  }

  @Test
  fun downloadedFile_ignoresAPartialDownload() {
    write(fixture.downloaded("$ITEM.epub.part"))

    assertThat(fixture.files().downloadedFile(ITEM)).isNull()
  }

  @Test
  fun downloadedFile_findsTheWholeFile_besideAPartialOne() {
    write(fixture.downloaded("$ITEM.epub.part"))
    write(fixture.downloaded())

    assertThat(fixture.files().downloadedFile(ITEM)?.name).isEqualTo("$ITEM.epub")
  }

  @Test
  fun deleting_removesPartialFiles() {
    val downloaded = fixture.downloaded("$ITEM.epub.part").also(::write)
    val cached = fixture.cached("$ITEM.epub.part").also(::write)

    fixture.files().deleteDownloaded(ITEM)
    fixture.files().deleteCached(ITEM)

    assertThat(SystemFileSystem.exists(downloaded)).isFalse()
    assertThat(SystemFileSystem.exists(cached)).isFalse()
  }
}
