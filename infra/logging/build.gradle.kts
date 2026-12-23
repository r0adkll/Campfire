// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

plugins {
  id("app.campfire.android.library")
  id("app.campfire.multiplatform")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)

        implementation(libs.kotlinx.atomicfu)
        api(libs.kotlinx.io.core)
      }
    }

    // Shared between the JVM and Android targets for the thread name and the crash drain,
    // so both can be unit tested from jvmTest.
    val jvmShared = create("jvmShared") {
      dependsOn(commonMain.get())
    }

    jvmMain {
      dependsOn(jvmShared)
    }

    androidMain {
      dependsOn(jvmShared)
    }

    jvmTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.kotlinx.coroutines.test)
      }
    }
  }
}
