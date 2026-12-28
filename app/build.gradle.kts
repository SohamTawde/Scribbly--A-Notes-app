plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.notes"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.example.notes"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        debug {
            if (providers.gradleProperty("isolatedDeviceTests").isPresent) applicationIdSuffix = ".qa"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = false
      shaders = false
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
    }
}

// Keep existing debug libraries intact when installing a signed public build.
androidComponents {
    onVariants(selector().withBuildType("release")) {
        it.applicationId.set("com.sohamtawde.scribbly")
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // Google account picker. WebView never loads a remote sign-in page.
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")
  implementation("com.google.crypto.tink:tink-android:1.16.0")
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Room
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  ksp(libs.androidx.room.compiler)

  // Coil
  implementation(libs.coil.compose)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  // Location and Geofencing
  implementation(libs.play.services.location)

  // CameraX
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)

  // Keep text recognition available on first use, even without a network.
  implementation(libs.mlkit.text.recognition)

  // Biometrics
  implementation(libs.androidx.biometric)
}

ksp {
    arg("room.generateKotlin", "true")
}



// Local development only. Never include a private key, Mongo credentials or a CA in a release.
val accountAssets = tasks.register<Sync>("prepareAccountAssets") {
    from("../accounts/public") { include("*.js", "account.css") }
    from("../website/app/backup.js")
    into(layout.buildDirectory.dir("generated/account-ui/account"))
}
val accountIssuer = tasks.register<Sync>("prepareAccountIssuer") {
    val home = System.getenv("LOCALAPPDATA")
    if (home != null) from("$home/SCRIBBLY-Local/issuer.crt")
    into(layout.buildDirectory.dir("generated/account-debug/account"))
}
android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/account-ui").get().asFile)
android.sourceSets.getByName("debug").assets.srcDir(layout.buildDirectory.dir("generated/account-debug").get().asFile)
tasks.named("preBuild").configure { dependsOn(accountAssets, accountIssuer) }
