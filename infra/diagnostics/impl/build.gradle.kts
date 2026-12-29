// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

plugins {
  id("app.campfire.android.library")
  id("app.campfire.multiplatform")
  id("app.campfire.di")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.infra.diagnostics.api)
        api(projects.infra.logging)

        implementation(projects.core)
        implementation(libs.kotlinx.io.core)
      }
    }

    val jvmShared = create("jvmShared") {
      dependsOn(commonMain.get())
    }

    jvmMain {
      dependsOn(jvmShared)
    }

    androidMain {
      dependsOn(jvmShared)

      dependencies {
        implementation(libs.androidx.activity.activity)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
      }
    }
  }
}
