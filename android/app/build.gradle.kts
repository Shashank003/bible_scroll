import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val uploadSigningFile = rootProject.file("keystore.properties")
val uploadSigning = Properties().apply {
    if (uploadSigningFile.exists()) uploadSigningFile.inputStream().use { load(it) }
}
val backendSettings = Properties().apply {
    val file = rootProject.file("backend.local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.coderustlers.stillword"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.coderustlers.stillword"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "1.0"
        val backendToken = backendSettings.getProperty("token", "").replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "AI_BACKEND_TOKEN", "\"$backendToken\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (uploadSigningFile.exists()) {
            create("upload") {
                storeFile = rootProject.file(uploadSigning.getProperty("storeFile"))
                storePassword = uploadSigning.getProperty("storePassword")
                keyAlias = uploadSigning.getProperty("keyAlias")
                keyPassword = uploadSigning.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            if (uploadSigningFile.exists()) signingConfig = signingConfigs.getByName("upload")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val media3Version = "1.9.4"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("com.android.billingclient:billing:8.3.0")
    implementation(libs.revenuecat.purchases)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
