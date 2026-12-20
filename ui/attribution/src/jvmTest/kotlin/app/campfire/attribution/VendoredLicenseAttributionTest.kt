// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

package app.campfire.attribution

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsAll
import assertk.assertions.each
import assertk.assertions.exists
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotNull
import assertk.fail
import com.mikepenz.aboutlibraries.Libs
import java.io.File
import kotlin.test.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Vendored modules under `thirdparty/` aren't Maven dependencies, so about-libraries never sees
 * them: each needs a hand-written entry under `config/aboutlibraries` for the licenses screen.
 * The plugin drops a malformed entry with only a log line, so this checks every vendored module
 * has a well-formed one, that it matches the module, and that the checked-in desktop and iOS
 * definitions were regenerated after it was added.
 */
class VendoredLicenseAttributionTest {

  private val repoRoot = File(System.getProperty("campfire.repoRoot") ?: "../..")
  private val config = repoRoot.resolve("config/aboutlibraries")

  private val vendoredModules: List<File> = repoRoot.resolve("thirdparty")
    .listFiles { file -> file.resolve("build.gradle.kts").isFile }
    .orEmpty()
    .sortedBy { it.name }

  private val customLicenses: Map<String, JsonObject> by lazy {
    config.resolve("licenses").listFiles { file -> file.extension == "json" }.orEmpty()
      .map { it.readJson() }
      .associateBy { it.string("hash") }
  }

  @Test
  fun `finds the vendored modules`() {
    assertThat(vendoredModules).isNotEmpty()
  }

  @Test
  fun `every vendored module has a library entry matching its README`() {
    vendoredModules.forEach { module ->
      val entry = libraryEntry(module)
      assertThat(entry.string("uniqueId"), "${module.name} uniqueId").isNotEmpty()
      assertThat(entry.string("name"), "${module.name} name").isNotEmpty()
      // The README records the vendored upstream version; a re-sync has to bump both
      val version = entry.string("artifactVersion")
      assertThat(module.resolve("README.md").readText(), "${module.name} README")
        .contains("v$version")
    }
  }

  @Test
  fun `every library entry belongs to a vendored module`() {
    val entries = config.resolve("libraries").listFiles { file -> file.extension == "json" }.orEmpty()
      .map { it.nameWithoutExtension }
    // A removed module's entry would otherwise keep crediting code the app no longer ships
    assertThat(vendoredModules.map { it.name }, "vendored modules").containsAll(*entries.toTypedArray())
  }

  @Test
  fun `every vendored module's license matches its LICENSE file`() {
    vendoredModules.forEach { module ->
      val licenses = libraryEntry(module)["licenses"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
      assertThat(licenses, "${module.name} licenses").isNotEmpty()
      val licenseText = module.resolve("LICENSE").readText()

      licenses.forEach { key ->
        val sharedMarkers = SHARED_LICENSES[key]
        if (sharedMarkers != null) {
          // A license whose text carries no per-project copyright can reuse the shared SPDX entry
          sharedMarkers.forEach { assertThat(licenseText, "${module.name} LICENSE").contains(it) }
        } else {
          val license = customLicenses[key]
          assertThat(license, "${module.name} custom license '$key'").isNotNull()
          // MIT and friends must ship the project's own copyright notice, so the entry carries
          // the vendored LICENSE verbatim
          assertThat(license!!.string("content").trim(), "${module.name} license text")
            .isEqualTo(licenseText.trim())
        }
      }
    }
  }

  @Test
  fun `checked-in desktop and iOS definitions include every vendored module`() {
    val uniqueIds = vendoredModules.map { libraryEntry(it).string("uniqueId") }
    CHECKED_IN_DEFINITIONS.forEach { path ->
      val definitions = repoRoot.resolve(path)
      assertThat(definitions).exists()
      // Parsed the way the platform loaders do, so the licenses must resolve too
      val libraries = Libs.Builder().withJson(definitions.readText()).build().libraries
        .associateBy { it.uniqueId }
      uniqueIds.forEach { uniqueId ->
        val library = libraries[uniqueId]
        assertThat(library, "$uniqueId in $path (regenerate with exportLibraryDefinitions)").isNotNull()
        val licenseTexts = library!!.licenses.map { it.licenseContent.orEmpty() }
        assertThat(licenseTexts, "$uniqueId licenses in $path").isNotEmpty()
        assertThat(licenseTexts, "$uniqueId license text in $path").each { it.isNotEmpty() }
      }
    }
  }

  private fun libraryEntry(module: File): JsonObject {
    val file = config.resolve("libraries/${module.name}.json")
    if (!file.isFile) fail("${module.name} has no about-libraries entry at ${file.relativeTo(repoRoot)}")
    return file.readJson()
  }

  private fun File.readJson(): JsonObject = Json.parseToJsonElement(readText()).jsonObject

  private fun JsonObject.string(key: String): String = this[key]?.jsonPrimitive?.content.orEmpty()

  private companion object {
    /** SPDX ids a vendored module may reference directly, with text its LICENSE must contain. */
    val SHARED_LICENSES = mapOf("Apache-2.0" to listOf("Apache License", "Version 2.0, January 2004"))

    val CHECKED_IN_DEFINITIONS = listOf(
      "app/desktop/src/main/resources/aboutlibraries.json",
      "app/ios/src/commonMain/composeResources/files/aboutlibraries.json",
    )
  }
}
