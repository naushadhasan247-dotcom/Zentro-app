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
    applicationId = "com.noushad.instagrand"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "1.0.2"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    ndk {
      abiFilters += listOf("arm64-v8a", "armeabi-v7a")
    }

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

    val envInsta = env("INSTA")
    val envFacebookAppId = env("FACEBOOK_APP_ID", env("FACEBOOK", "000000000000000"))
    val envFacebookClientToken = env("FACEBOOK_CLIENT_TOKEN", "unset")
    val envGemini = env("GEMINI_API_KEY", "MY_GEMINI_API_KEY")

    // AdMob (defaults are Google's public TEST ids, safe for development)
    val envAdMobAppId = env("ADMOB_APP_ID", "ca-app-pub-3940256099942544~3347511713")
    val envAdMobRewarded = env("ADMOB_REWARDED_UNIT_ID", "ca-app-pub-3940256099942544/5224354917")
    val envAdMobInterstitial = env("ADMOB_INTERSTITIAL_UNIT_ID", "ca-app-pub-3940256099942544/1033173712")
    // Cloudinary (unsigned upload preset: no secret inside the APK)
    val envCloudinaryName = env("CLOUDINARY_CLOUD_NAME")
    val envCloudinaryPreset = env("CLOUDINARY_UPLOAD_PRESET")
    // Start.io
    val envStartIoAppId = env("STARTIO_APP_ID")
    // Unity Ads
    val envUnityGameId = env("UNITY_GAME_ID")
    val envUnityRewarded = env("UNITY_REWARDED_PLACEMENT", "Rewarded_Android")
    val envUnityInterstitial = env("UNITY_INTERSTITIAL_PLACEMENT", "Interstitial_Android")

    // Version code used by the Force Update check. GitHub Actions passes the run number; local builds use 1.
    versionCode = env("APP_VERSION_CODE", "2").toIntOrNull() ?: 2
    versionName = env("APP_VERSION_NAME", "1.0.$versionCode")

    // Supabase / Cloudflare R2 / TURN / OneSignal. AppConfig.kt (single file) falls back to these when its own constants are empty.
    listOf(
      "SUPABASE_URL", "SUPABASE_ANON_KEY", "ONESIGNAL_APP_ID",
      "R2_ACCOUNT_ID", "R2_BUCKET", "R2_PUBLIC_BASE_URL", "R2_UPLOAD_ENDPOINT",
      "TURN_URL", "TURN_USERNAME", "TURN_CREDENTIAL"
    ).forEach { name -> buildConfigField("String", name, "\"${env(name)}\"") }

    buildConfigField("boolean", "ADS_TEST_MODE", (env("ADS_TEST_MODE", "false").lowercase() == "true").toString())
    buildConfigField("String", "INSTA", "\"$envInsta\"")
    buildConfigField("String", "FACEBOOK_APP_ID", "\"$envFacebookAppId\"")
    buildConfigField("String", "FACEBOOK_CLIENT_TOKEN", "\"$envFacebookClientToken\"")
    buildConfigField("String", "GEMINI_API_KEY", "\"$envGemini\"")
    buildConfigField("String", "ADMOB_APP_ID", "\"$envAdMobAppId\"")
    buildConfigField("String", "ADMOB_REWARDED_UNIT_ID", "\"$envAdMobRewarded\"")
    buildConfigField("String", "ADMOB_INTERSTITIAL_UNIT_ID", "\"$envAdMobInterstitial\"")
    buildConfigField("String", "CLOUDINARY_CLOUD_NAME", "\"$envCloudinaryName\"")
    buildConfigField("String", "CLOUDINARY_UPLOAD_PRESET", "\"$envCloudinaryPreset\"")
    buildConfigField("String", "STARTIO_APP_ID", "\"$envStartIoAppId\"")
    buildConfigField("String", "UNITY_GAME_ID", "\"$envUnityGameId\"")
    buildConfigField("String", "UNITY_REWARDED_PLACEMENT", "\"$envUnityRewarded\"")
    buildConfigField("String", "UNITY_INTERSTITIAL_PLACEMENT", "\"$envUnityInterstitial\"")

    resValue("string", "admob_app_id", envAdMobAppId)
    resValue("string", "admob_rewarded_unit_id", envAdMobRewarded)
    resValue("string", "facebook_app_id", envFacebookAppId)
    resValue("string", "facebook_client_token", envFacebookClientToken)
    // Start.io needs a non-empty value in the manifest; the SDK is only initialised when the real id is set.
    resValue("string", "startio_app_id", envStartIoAppId.ifEmpty { "000000000" })
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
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
  implementation("com.google.android.gms:play-services-ads:25.4.0")
  implementation("com.startapp:inapp-sdk:5.4.0")
  implementation("com.unity3d.ads:unity-ads:4.19.0")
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
