// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.reader

import app.campfire.home.ui.libraryItem
import app.campfire.home.ui.media
import app.campfire.reader.EbookFilesFixture.Companion.ITEM
import assertk.assertThat
import assertk.assertions.containsOnly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

class EbookFilesTest {

  private val fixture = EbookFilesFixture()

  @AfterTest
  fun cleanUp() = fixture.cleanUp()

  @Test
  fun downloadedAndCachedPaths_rejectUnsafeItemIdsAndFormats() {
    val files = fixture.files()
    val unsafe = listOf("", ".", "..", "../escape", "a/b", "a\\b", "a b", "a%2Fb", "a\u0000b")

    unsafe.forEach { value ->
      assertFailsWith<IllegalArgumentException> { files.cached(value, "epub") }
      assertFailsWith<IllegalArgumentException> { files.downloaded(ITEM, value) }
    }

    assertThat(files.cached(ITEM, "epub")).isEqualTo(fixture.cached())
    assertThat(files.downloaded(ITEM, "epub")).isEqualTo(fixture.downloaded())
  }

  @Test
  fun fetch_rejectsUnsafeItemIdsAndPathsBeforeMakingARequest() = runTest {
    val files = fixture.files()

    assertFailsWith<IllegalArgumentException> {
      files.fetch("../escape", fixture.cached())
    }
    val outside = Path(Path(fixture.storage.cacheDirectory()).parent!!, "outside.epub")
    assertFailsWith<IllegalArgumentException> {
      files.fetch(ITEM, outside)
    }
    assertFailsWith<IllegalArgumentException> {
      files.fetch(ITEM, Path(fixture.storage.downloadDirectory(), "../escape.epub"))
    }

    assertThat(fixture.requests).isEqualTo(emptyList())
    assertThat(SystemFileSystem.exists(outside)).isFalse()
  }

  @Test
  fun deleteDownloaded_ignoresUnsafeItemIdsAndNeverDeletesOutsideTheDirectory() = runTest {
    SystemFileSystem.createDirectories(Path(fixture.storage.downloadDirectory()))
    val parent = Path(fixture.storage.downloadDirectory()).parent!!
    val victim = Path(parent, "victim.txt")
    write(victim, "keep")
    val valid = Path(fixture.storage.downloadDirectory(), "$ITEM.epub")
    write(valid, "book")

    val files = fixture.files()
    files.deleteDownloaded("..")
    files.deleteDownloaded("../victim")
    files.deleteDownloaded("../downloads/$ITEM")
    files.deleteCached("../victim")

    assertThat(SystemFileSystem.exists(victim)).isTrue()
    assertThat(SystemFileSystem.exists(valid)).isTrue()

    SystemFileSystem.delete(victim, mustExist = false)
  }

  @Test
  fun deleteDownloaded_removesOnlyThatItemsFilesIncludingPartials() = runTest {
    val own = fixture.downloaded("$ITEM.epub")
    val ownPart = fixture.downloaded("$ITEM.epub.part")
    val other = fixture.downloaded("item-2.epub")
    write(own, "own")
    write(ownPart, "partial")
    write(other, "other")

    fixture.files().deleteDownloaded(ITEM)

    assertThat(SystemFileSystem.exists(own)).isFalse()
    assertThat(SystemFileSystem.exists(ownPart)).isFalse()
    assertThat(SystemFileSystem.exists(other)).isTrue()
  }

  @Test
  fun downloadedFiles_skipsUnsafeNames() = runTest {
    val dir = Path(fixture.storage.downloadDirectory())
    SystemFileSystem.createDirectories(dir)
    val valid = fixture.downloaded("$ITEM.epub")
    write(valid, "book")
    write(fixture.downloaded("other_id-2.pdf"), "other")
    write(Path(dir, "$ITEM.epub.part"), "partial")
    write(Path(dir, "$ITEM..."), "junk")
    write(Path(dir, "$ITEM.evil..txt"), "junk")

    val files = fixture.files()

    assertThat(files.downloadedFile(ITEM)).isEqualTo(valid)
    assertThat(files.downloadedFiles()[ITEM]).isEqualTo(valid)
    assertThat(files.downloadedFiles().keys).containsOnly(ITEM, "other_id-2")
  }

  @Test
  fun repositoryOpen_rejectsUnsafeIdsAndFormatsWithoutFetching() = runTest {
    val repository = fixture.repository()

    assertThat(repository.open("../escape").isFailure).isTrue()
    fixture.items.libraryItem = libraryItem(id = ITEM, media = media(ebookFormat = "../evil.epub"))
    assertThat(repository.open(ITEM).isFailure).isTrue()

    assertThat(fixture.requests).isEqualTo(emptyList())
    assertThat(SystemFileSystem.exists(Path(fixture.storage.cacheDirectory()))).isFalse()
  }

  private fun write(file: Path, text: String) {
    SystemFileSystem.createDirectories(file.parent!!)
    SystemFileSystem.sink(file).buffered().use { it.write(text.encodeToByteArray()) }
  }
}
