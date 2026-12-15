plugins {
  id("com.android.application")
}

android {
  namespace = "com.moonglass.launcher"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.moonglass.launcher"
    minSdk = 26
    targetSdk = 34
    versionCode = 1
    versionName = "1.0"
  }

  buildTypes {
    // Debug-signed so the APK installs directly, no keystore needed.
    release {
      isMinifyEnabled = false
      signingConfig = signingConfigs.getByName("debug")
    }
  }
  lint {
    checkReleaseBuilds = false
    abortOnError = false
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
}
