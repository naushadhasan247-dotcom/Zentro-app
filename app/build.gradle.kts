plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.arshfaris.app"

    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // All IDs come from environment variables (GitHub Actions secrets) or the local .env file.
    // Nothing secret is hard-coded here. Empty value = that network stays disabled at runtime.
    val dotEnv: Map<String, String> = rootProject.file(".env").takeIf { it.exists() }
      ?.readLines()
      ?.mapNotNull { line ->
        val t = line.trim()
        if (t.isEmpty() || t.startsWith("#") || !t.contains("=")) null
        else t.substringBefore("=").trim() to t.substringAfter("=").trim().trim('"')
      }
      ?.toMap() ?: emptyMap()
    fun env(name: String, default: String = ""): String {
      val fromEnv = System.getenv(name)?.trim()
      if (!fromEnv.isNullOrEmpty()) return fromEnv
      val fromFile = dotEnv[name]
      if (!fromFile.isNullOrEmpty()) return fromFile
      return default
    }
    fun javaString(value: String): String =
      if (value.isEmpty()) "new String()"
      else "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

    val envInsta = env("INSTA")
    val envFacebookAppId = env("FACEBOOK_APP_ID")
    val envFacebookClientToken = env("FACEBOOK_CLIENT_TOKEN")

    // Release uses configured IDs only; the debug build type below supplies Google's test IDs.
    val envAdMobAppId = env("ADMOB_APP_ID")
    val envAdMobRewarded = env("ADMOB_REWARDED_UNIT_ID")
    val envAdMobInterstitial = env("ADMOB_INTERSTITIAL_UNIT_ID")
    // Cloudinary (unsigned upload preset: no secret inside the APK)
    val envCloudinaryName = env("CLOUDINARY_CLOUD_NAME")
    val envCloudinaryPreset = env("CLOUDINARY_UPLOAD_PRESET")
    // Start.io
    val envStartIoAppId = env("STARTIO_APP_ID")
    // Unity Ads
    val envUnityGameId = env("UNITY_GAME_ID")
    val envUnityRewarded = env("UNITY_REWARDED_PLACEMENT")
    val envUnityInterstitial = env("UNITY_INTERSTITIAL_PLACEMENT")
    val envFirebaseApiKey = env("FIREBASE_API_KEY")
    val envFirebaseApplicationId = env("FIREBASE_APPLICATION_ID")
    val envFirebaseProjectId = env("FIREBASE_PROJECT_ID")
    val envFirebaseSenderId = env("FIREBASE_SENDER_ID")

    // Version code used by the Force Update check. GitHub Actions passes the run number; local builds use 1.
    versionCode = env("APP_VERSION_CODE", "1").toIntOrNull() ?: 1
    versionName = env("APP_VERSION_NAME", "1.0.$versionCode")

    // Supabase / Cloudflare R2 / OneSignal. AppConfig.kt (single file) falls back to these when its own constants are empty.
    listOf(
      "SUPABASE_URL", "SUPABASE_ANON_KEY", "ONESIGNAL_APP_ID",
      "R2_ACCOUNT_ID", "R2_BUCKET", "R2_PUBLIC_BASE_URL", "R2_UPLOAD_ENDPOINT",
    ).forEach { name -> buildConfigField("String", name, javaString(env(name))) }
    buildConfigField("String", "FACEBOOK_APP_ID", javaString(envFacebookAppId))
    buildConfigField("String", "FACEBOOK_CLIENT_TOKEN", javaString(envFacebookClientToken))

    buildConfigField("boolean", "ADS_TEST_MODE", (env("ADS_TEST_MODE", "false").lowercase() == "true").toString())
    buildConfigField("String", "INSTA", javaString(envInsta))
    buildConfigField("String", "ADMOB_APP_ID", javaString(envAdMobAppId))
    buildConfigField("String", "ADMOB_REWARDED_UNIT_ID", javaString(envAdMobRewarded))
    buildConfigField("String", "ADMOB_INTERSTITIAL_UNIT_ID", javaString(envAdMobInterstitial))
    buildConfigField("String", "CLOUDINARY_CLOUD_NAME", javaString(envCloudinaryName))
    buildConfigField("String", "CLOUDINARY_UPLOAD_PRESET", javaString(envCloudinaryPreset))
    buildConfigField("String", "STARTIO_APP_ID", javaString(envStartIoAppId))
    buildConfigField("String", "UNITY_GAME_ID", javaString(envUnityGameId))
    buildConfigField("String", "UNITY_REWARDED_PLACEMENT", javaString(envUnityRewarded))
    buildConfigField("String", "UNITY_INTERSTITIAL_PLACEMENT", javaString(envUnityInterstitial))
    buildConfigField("String", "FIREBASE_API_KEY", javaString(envFirebaseApiKey))
    buildConfigField("String", "FIREBASE_APPLICATION_ID", javaString(envFirebaseApplicationId))
    buildConfigField("String", "FIREBASE_PROJECT_ID", javaString(envFirebaseProjectId))
    buildConfigField("String", "FIREBASE_SENDER_ID", javaString(envFirebaseSenderId))

    resValue("string", "admob_app_id", envAdMobAppId)
    resValue("string", "admob_rewarded_unit_id", envAdMobRewarded)
    // Start.io needs a non-empty value in the manifest; the SDK is only initialised when the real id is set.
    resValue("string", "startio_app_id", envStartIoAppId)
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
  }

  buildTypes {
    getByName("debug") {
      buildConfigField("boolean", "ADS_TEST_MODE", "true")
      buildConfigField("String", "ADMOB_APP_ID", "\"ca-app-pub-3940256099942544~3347511713\"")
      buildConfigField("String", "ADMOB_REWARDED_UNIT_ID", "\"ca-app-pub-3940256099942544/5224354917\"")
      buildConfigField("String", "ADMOB_INTERSTITIAL_UNIT_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
      resValue("string", "admob_app_id", "ca-app-pub-3940256099942544~3347511713")
    }
            release {
            buildConfigField("boolean", "ADS_TEST_MODE", "false")
            isCrunchPngs = true
            isMinifyEnabled = true
            isShrinkResources = true
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }

  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
    resValues = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
  listOf(
    "SUPABASE_URL", "SUPABASE_ANON_KEY", "ONESIGNAL_APP_ID",
    "R2_ACCOUNT_ID", "R2_BUCKET", "R2_PUBLIC_BASE_URL", "R2_UPLOAD_ENDPOINT",
    "FACEBOOK_APP_ID", "FACEBOOK_CLIENT_TOKEN",
    "INSTA", "ADS_TEST_MODE", "ADMOB_APP_ID", "ADMOB_REWARDED_UNIT_ID",
    "ADMOB_INTERSTITIAL_UNIT_ID", "CLOUDINARY_CLOUD_NAME", "CLOUDINARY_UPLOAD_PRESET",
    "STARTIO_APP_ID", "UNITY_GAME_ID", "UNITY_REWARDED_PLACEMENT",
    "UNITY_INTERSTITIAL_PLACEMENT", "FIREBASE_API_KEY", "FIREBASE_APPLICATION_ID",
    "FIREBASE_PROJECT_ID", "FIREBASE_SENDER_ID"
  ).forEach { ignoreList.add(it) }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.video)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  implementation("androidx.media3:media3-exoplayer:1.8.0")
  implementation("androidx.media3:media3-ui:1.8.0")
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)

  // Native WebRTC plus the existing ad networks
  implementation("io.getstream:stream-webrtc-android:1.3.10")
  implementation("io.agora.rtc:full-sdk:4.6.4")
  implementation("com.google.android.gms:play-services-ads:25.4.0")
  implementation("com.startapp:inapp-sdk:5.4.0")
  implementation("com.unity3d.ads:unity-ads:4.19.0")
  implementation("com.google.firebase:firebase-messaging:24.1.2")
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
