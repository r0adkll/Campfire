// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only
import app.campfire.convention.campfireBuildCommit

plugins {
  id("app.campfire.multiplatform")
  id("app.campfire.compose")
  id("app.campfire.di")
  alias(libs.plugins.about.libraries)
  alias(libs.plugins.buildConfig)
}

buildConfig {
  packageName("app.campfire.ios")
  campfireBuildCommit().declare { type, name, value -> buildConfigField(type, name, value) }
  useKotlinOutput { internalVisibility = true }
}

kotlin {
  compilerOptions {
    freeCompilerArgs.add("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api")
  }

  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.app.common)
        implementation(libs.compose.components.resources)
        implementation(libs.haze.glass)
      }
    }
  }
}

aboutLibraries {
  // Vendored modules under thirdparty/ aren't Maven dependencies, so their entries live here
  collect.configPath = layout.settingsDirectory.dir("config/aboutlibraries")
  // iOS loads a checked-in copy: refresh it with :app:ios:exportLibraryDefinitions. The plugin can't
  // export the iOS classpaths on their own, so no variant is set: every classpath is merged, which
  // also credits some JVM-only libraries but never leaves out one iOS ships
  export {
    outputFile = file("src/commonMain/composeResources/files/aboutlibraries.json")
    prettyPrint = true
  }
}
