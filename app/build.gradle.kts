plugins {
  id("com.android.application")
}

// CI passes the GitHub run number so every build has a higher version.
// Local builds fall back to 1/1.0 unless -PversionCode/-PversionName are supplied.
val buildNumber = providers.gradleProperty("versionCode").orNull?.toIntOrNull() ?: 1
val buildName = providers.gradleProperty("versionName").orNull ?: "1.0"

// Release signing comes from the environment so no key or password is ever committed.
// The workflow decodes the keystore into $RUNNER_TEMP and verifies these are present.
val keystorePath = System.getenv("KEYSTORE_PATH")
val keystorePassword = System.getenv("KEYSTORE_PASSWORD")
val keyAliasName = System.getenv("KEY_ALIAS")
val keyPasswordValue = System.getenv("KEY_PASSWORD")
val hasReleaseSigning = !keystorePath.isNullOrBlank() &&
    !keystorePassword.isNullOrBlank() &&
    !keyAliasName.isNullOrBlank() &&
    !keyPasswordValue.isNullOrBlank()

android {
  namespace = "com.moonglass.launcher"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.moonglass.launcher"
    minSdk = 26
    targetSdk = 34
    versionCode = buildNumber
    versionName = buildName
  }

  signingConfigs {
    if (hasReleaseSigning) {
      create("release") {
        storeFile = file(keystorePath!!)
        storePassword = keystorePassword
        keyAlias = keyAliasName
        keyPassword = keyPasswordValue
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      // Local builds without the CI secrets stay installable with the debug key.
      // CI verifies the release secrets before building, so a green CI APK is release-signed.
      signingConfig = if (hasReleaseSigning) {
        signingConfigs.getByName("release")
      } else {
        signingConfigs.getByName("debug")
      }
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

dependencies {
  testImplementation("junit:junit:4.13.2")
}
