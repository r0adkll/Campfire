// Copyright 2026, Drew Heavner and the Campfire project contributors
// SPDX-License-Identifier: GPL-3.0-only

@file:Suppress("UnstableApiUsage")

import app.campfire.convention.campfireBuildCommit
import app.campfire.convention.campfireVersionCode
import app.campfire.convention.campfireVersionName
import app.campfire.convention.deriveVersionCode
import app.campfire.convention.normalizeFossReleasePgMapId

plugins {
  id("app.campfire.android.application")
  id("app.campfire.kotlin.android")
  id("app.campfire.compose")
  id("app.campfire.di")
  alias(libs.plugins.about.libraries)
  alias(libs.plugins.baselineprofile)
  alias(libs.plugins.drop)
}

kotlin {
  compilerOptions {
    freeCompilerArgs.add("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api")
  }
}

android {
  namespace = "app.campfire.android"

  defaultConfig {
    applicationId = "app.campfire.android"

    versionCode = campfireVersionCode()
    versionName = campfireVersionName()

    campfireBuildCommit().declare { type, name, value -> buildConfigField(type, name, value) }

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  buildFeatures {
    compose = true
    buildConfig = true
  }

  flavorDimensions += "default"

  productFlavors {
    create("standard")

    create("alpha") {
      applicationIdSuffix = ".alpha"
      versionNameSuffix = "-alpha"
    }

    // Tagged releases distributed through Drop: same applicationId and signing key as
    // standard, but self-updates through Drop instead of Play.
    create("beta") {
    }

    // 100% FOSS build for F-Droid: same applicationId as standard, but the flavor-scoped
    // proprietary modules (Firebase, Mixpanel, ML Kit, Cast) are never wired in.
    create("foss") {
    }
  }

  dependenciesInfo {
    // The Play-encrypted dependency metadata block is useless outside Google Play and
    // F-Droid flags APKs that carry it. Play consumes it from the AAB instead.
    includeInApk = false
    includeInBundle = true
  }

  sourceSets {
    matching {
      it.name == "alphaRelease" || it.name == "betaRelease"
    }.configureEach {
      kotlin.directories.add("src/preRelease/kotlin")
      manifest.srcFile("src/preRelease/AndroidManifest.xml")
    }
  }

  signingConfigs {
    getByName("debug") {
      storeFile = rootProject.file("app/signing/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }

    // The internal key every Drop-distributed alpha (pull requests and main) is signed with, so
    // testers can move between them without reinstalling. Never the Play upload key.
    if (rootProject.file("app/signing/drop.keystore").exists()) {
      create("drop") {
        storeFile = rootProject.file("app/signing/drop.keystore")
        storePassword = providers.gradleProperty("CAMPFIRE_DROP_KEYSTORE_PWD").orNull.orEmpty()
        keyAlias = "drop"
        keyPassword = providers.gradleProperty("CAMPFIRE_DROP_KEYSTORE_PWD").orNull.orEmpty()
      }
    }

    if (rootProject.file("app/signing/campfire.keystore").exists()) {
      create("release") {
        storeFile = file("../signing/campfire.keystore")
        storePassword = providers.gradleProperty("CAMPFIRE_KEYSTORE_PWD").orNull.orEmpty()
        keyAlias = "audiobooks"
        keyPassword = providers.gradleProperty("CAMPFIRE_KEY_PWD").orNull.orEmpty()
      }
    }
  }

  buildTypes {
    debug {
      signingConfig = signingConfigs["debug"]
      versionNameSuffix = "-dev"
    }

    getByName("release") {
      val releaseSigning = signingConfigs.findByName("release")
      // A versioned (tagged) release must never fall back to the committed debug key:
      // IzzyOnDroid rejects debug-signed APKs and users couldn't upgrade across keys.
      check(releaseSigning != null || !providers.gradleProperty("CAMPFIRE_VERSIONNAME").isPresent) {
        "CAMPFIRE_VERSIONNAME is set but app/signing/campfire.keystore is missing; " +
          "refusing to sign a versioned release build with the debug key."
      }
      signingConfig = releaseSigning ?: signingConfigs["debug"]
      isMinifyEnabled = true
      isShrinkResources = true

      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "base-proguard-rules.pro",
        "prod-proguard-rules.pro",
      )
    }

    create("benchmarkRelease") {
      signingConfig = signingConfigs.findByName("release") ?: signingConfigs["debug"]
      // Minified like release so benchmarks measure the code users run.
      isMinifyEnabled = true
      // Installs alongside a real Campfire install instead of replacing it.
      applicationIdSuffix = ".benchmark"
      setProguardFiles(
        listOf(
          getDefaultProguardFile("proguard-android-optimize.txt"),
          "base-proguard-rules.pro",
        ),
      )
    }

    create("nonMinifiedRelease") {
      signingConfig = signingConfigs.findByName("release") ?: signingConfigs["debug"]
    }
  }
}

androidComponents {
  // Every debug build, whatever its flavor, is one install beside the store, Alpha and Beta apps:
  // switching flavors locally replaces it rather than any of those.
  onVariants(selector().withBuildType("debug")) { variant ->
    variant.applicationId.set("app.campfire.android.debug")
  }

  // A build type's signing config wins over a flavor's, so the alpha override goes on the variant.
  onVariants(selector().withFlavor("default" to "alpha").withBuildType("release")) { variant ->
    android.signingConfigs.findByName("drop")?.let { variant.signingConfig.from(it) }
  }
}

drop {
  serverUrl = "https://drop.thescavengers.software"
  enableFor { it.buildType == "release" && it.flavorName in setOf("alpha", "beta") }
  // Local (unstamped) builds follow these; CI builds follow their Stamp.
  channelFor { if (it.flavorName == "beta") "beta" else null }
}

// Guards the source-of-truth invariant: campfire.versionCode must equal
// deriveVersionCode(campfire.version). The build reads campfire.versionCode directly, so a drift
// would silently ship the wrong code. Run in CI on every push (see build.yml).
tasks.register("verifyVersionCode") {
  group = "verification"
  description = "Assert campfire.versionCode == deriveVersionCode(campfire.version)."
  val versionName = providers.gradleProperty("campfire.version")
  val versionCode = providers.gradleProperty("campfire.versionCode")
  doLast {
    val name = versionName.get()
    val expected = deriveVersionCode(name)
      ?: error("campfire.version '$name' is not a valid semver (major.minor.patch[-rcN])")
    val actual = versionCode.orNull?.toIntOrNull()
      ?: error("campfire.versionCode is missing or not an integer")
    check(actual == expected) {
      "campfire.versionCode ($actual) != deriveVersionCode(campfire.version=$name) ($expected). " +
        "Update gradle.properties so the two agree."
    }
    logger.lifecycle("campfire.versionCode $actual matches campfire.version $name")
  }
}

// Normalize R8's pg-map-id in the foss release DEX so F-Droid's rebuild is byte-identical to ours.
normalizeFossReleasePgMapId()

baselineProfile {
  dexLayoutOptimization = true
  saveInSrc = true
  mergeIntoMain = true

  // F-Droid does a byte-for-byte reproducible build of the foss flavor and startup profiles break these.
  // (https://f-droid.org/docs/Reproducible_Builds/)
  variants {
    create("foss") {
      dexLayoutOptimization = false
    }
  }
}

aboutLibraries {
  // Vendored modules under thirdparty/ aren't Maven dependencies, so their entries live here
  collect.configPath = layout.settingsDirectory.dir("config/aboutlibraries")
  export.prettyPrint = true
}

dependencies {
  implementation(projects.app.common)
  implementation(projects.common.screens)
  implementation(projects.infra.logging)

  // Proprietary integrations are wired per flavor so the foss flavor ships without them.

  // On-device AI theme generation (Gemini Nano via ML Kit)
  "standardImplementation"(projects.ui.theming.ai)
  "alphaImplementation"(projects.ui.theming.ai)
  "betaImplementation"(projects.ui.theming.ai)

  // Mixpanel analytics (opt-in, off by default)
  "standardImplementation"(projects.data.analytics.mixpanel)
  "alphaImplementation"(projects.data.analytics.mixpanel)
  "betaImplementation"(projects.data.analytics.mixpanel)

  // Google Cast remote playback (play-services-cast-framework + media3-cast)
  "standardImplementation"(projects.infra.audioplayer.cast)
  "alphaImplementation"(projects.infra.audioplayer.cast)
  "betaImplementation"(projects.infra.audioplayer.cast)

  "standardImplementation"(projects.data.account.blockstore)
  "alphaImplementation"(projects.data.account.blockstore)
  "betaImplementation"(projects.data.account.blockstore)

  // Firebase Crashlytics — release variants only, matching the previous src/release
  // FirebaseInitializer behavior (debug builds never initialize Firebase). These
  // variant-scoped configurations are created late by AGP, so they're added lazily.
  val crashlyticsVariants = setOf(
    "standardReleaseImplementation",
    "alphaReleaseImplementation",
    "betaReleaseImplementation",
  )
  configurations.matching { it.name in crashlyticsVariants }.configureEach {
    dependencies.add(project.dependencies.create(projects.data.crashreporting.firebase))
  }

  // Google Play in-app updates — only the Play-distributed production variant self-updates
  // through Play; alpha/beta update through Drop and foss updates via its store.
  configurations.matching { it.name == "standardReleaseImplementation" }.configureEach {
    dependencies.add(project.dependencies.create(libs.google.play.app.update.get()))
  }

  // Drop's Update sheet, for the variants the Drop plugin gives the SDK (src/preRelease).
  configurations
    .matching { it.name == "alphaReleaseImplementation" || it.name == "betaReleaseImplementation" }
    .configureEach {
      dependencies.add(project.dependencies.create(libs.drop.ui.get()))
    }

  implementation(libs.about.libraries.core)

  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.fragment)
  implementation(libs.androidx.browser)
  implementation(libs.androidx.compose.ui)

  implementation(libs.circuit.runtime)
  implementation(libs.circuit.foundation)
  implementation(libs.androidx.profileinstaller)

  baselineProfile(projects.app.baselineprofile)
  implementation(libs.androidx.compose.runtime.tracing)

  "benchmarkReleaseImplementation"(libs.androidx.tracing.perfetto)
  "benchmarkReleaseImplementation"(libs.androidx.tracing.perfetto.binary)

  debugImplementation(libs.androidx.tracing.perfetto)
  debugImplementation(libs.androidx.tracing.perfetto.binary)

  debugImplementation(libs.leakCanary)

  debugImplementation(libs.livewire.client)
  debugImplementation(libs.livewire.plugin.database)
  debugImplementation(libs.livewire.plugin.network.core)
  debugImplementation(libs.livewire.plugin.recomposition)

  debugImplementation(libs.androidx.lifecycle.process)
  debugImplementation(libs.media3.session)
}
