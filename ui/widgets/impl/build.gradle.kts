// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only
plugins {
  id("app.campfire.android.library")
  id("app.campfire.multiplatform")
  id("app.campfire.compose")
  id("app.campfire.di")
}

kotlin {
  android {
    namespace = "app.campfire.widgets"
  }

  sourceSets {
    commonMain {
      dependencies {
        api(projects.ui.widgets.api)

        implementation(projects.core)
        implementation(projects.common.compose)
        implementation(projects.features.sessions.api)
        implementation(projects.features.settings.api)
        implementation(projects.infra.audioplayer.api)

        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)
        implementation(libs.kotlinx.serialization.json)
      }
    }

    iosMain {
      dependencies {
        implementation(projects.data.network.api)
        implementation(libs.ktor.client.core)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
      }
    }

    androidMain {
      dependencies {
        implementation(projects.features.home.api)
        implementation(projects.ui.theming.api)
        implementation(projects.data.account.api)

        implementation(libs.androidx.core.ktx)
        implementation(libs.androidx.glance.appwidget)
        implementation(libs.androidx.glance.material3)

        implementation(libs.coil)
        implementation(libs.coil.networking.okhttp)
      }
    }
  }
}
