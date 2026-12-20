// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

plugins {
  id("app.campfire.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.common.compose)

        implementation(libs.about.libraries.compose.m3)
        implementation(libs.compose.components.resources)
      }
    }

    jvmTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.kotlinx.serialization.json)
      }
    }
  }
}

// VendoredLicenseAttributionTest reads the vendored modules and the about-libraries config from the
// repository, so they are inputs of the test run.
tasks.withType<Test>().configureEach {
  val repoRoot = layout.settingsDirectory
  systemProperty("campfire.repoRoot", repoRoot.asFile.relativeTo(projectDir).path)
  inputs.dir(repoRoot.dir("config/aboutlibraries"))
    .withPathSensitivity(PathSensitivity.RELATIVE)
    .withPropertyName("aboutLibrariesConfig")
  inputs.files(
    fileTree(repoRoot.dir("thirdparty")) { include("*/build.gradle.kts", "*/LICENSE", "*/README.md") },
    repoRoot.file("app/desktop/src/main/resources/aboutlibraries.json"),
    repoRoot.file("app/ios/src/commonMain/composeResources/files/aboutlibraries.json"),
  )
    .withPathSensitivity(PathSensitivity.RELATIVE)
    .withPropertyName("vendoredModules")
}
