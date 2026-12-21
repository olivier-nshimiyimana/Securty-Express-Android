import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun localProp(key: String, default: String = ""): String =
    (localProperties.getProperty(key) ?: default).replace("\"", "\\\"")

android {
    namespace = "com.securityexpress.patrol"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.securityexpress.patrol"
        minSdk = 26
        targetSdk = 34
        versionCode = 5
        versionName = "1.4"

        buildConfigField(
            "String",
            "OFFICER_API_BASE_URL",
            "\"${localProp("OFFICER_API_BASE_URL", "https://securityexpress.vercel.app")}\""
        )
        buildConfigField(
            "String",
            "OFFICER_API_KEY",
            "\"${localProp("OFFICER_API_KEY", "")}\""
        )
        // Must match a station primary/backup (or home patrol override) on the web admin.
        buildConfigField(
            "String",
            "OFFICER_PATROL_PHONE",
            "\"${localProp("OFFICER_PATROL_PHONE", "")}\""
        )
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:core:1.6.1")
}
