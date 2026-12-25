import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val apiBaseUrl = (project.findProperty("apiBaseUrl") as String?) ?: "https://api.akinorev.su"

val cdnBaseUrl = (project.findProperty("cdnBaseUrl") as String?) ?: "https://cdn.akinorev.su"

val siteUrl = ((project.findProperty("siteUrl") as String?) ?: "https://akinorev.su").trimEnd('/')

val legalType = (project.findProperty("legalType") as String?)
    ?: System.getenv("NUXT_PUBLIC_LEGALTYPE")
    ?: "selfemployed"
val legalName = (project.findProperty("legalName") as String?)
    ?: System.getenv("NUXT_PUBLIC_LEGALNAME")
    ?: "Akinorev"
val legalTinn = (project.findProperty("legalTinn") as String?)
    ?: System.getenv("NUXT_PUBLIC_TINN")
    ?: "0000000000"
val legalOgrn = (project.findProperty("legalOgrn") as String?)
    ?: System.getenv("NUXT_PUBLIC_OGRN")
    ?: "000000000000000"

val appVersionCode = (project.findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 1
val appVersionName = (project.findProperty("appVersionName") as String?)?.trim()?.takeIf { it.isNotEmpty() } ?: "1.0"

val firebaseAppId = (project.findProperty("firebaseAppId") as String?) ?: System.getenv("FIREBASE_APP_ID") ?: ""
val firebaseApiKey = (project.findProperty("firebaseApiKey") as String?) ?: System.getenv("FIREBASE_API_KEY") ?: ""
val firebaseProjectId = (project.findProperty("firebaseProjectId") as String?) ?: System.getenv("FIREBASE_PROJECT_ID") ?: ""
val firebaseGcmSenderId = (project.findProperty("firebaseGcmSenderId") as String?) ?: System.getenv("FIREBASE_GCM_SENDER_ID") ?: ""

val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun signingValue(property: String, env: String): String? =
    (keystoreProperties.getProperty(property) ?: System.getenv(env))?.trim()?.takeIf { it.isNotEmpty() }

val releaseStoreFile = signingValue("storeFile", "ANDROID_KEYSTORE_PATH")
val releaseStorePassword = signingValue("storePassword", "ANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "ANDROID_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "ANDROID_KEY_PASSWORD")
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { !it.isNullOrBlank() }

android {
    namespace = "ru.fet1sov.akinorev"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "ru.fet1sov.akinorev"
        minSdk = 30
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("String", "CDN_BASE_URL", "\"$cdnBaseUrl\"")
        buildConfigField("String", "SITE_URL", "\"$siteUrl\"")
        buildConfigField("String", "LEGAL_TYPE", "\"$legalType\"")
        buildConfigField("String", "LEGAL_NAME", "\"$legalName\"")
        buildConfigField("String", "LEGAL_TINN", "\"$legalTinn\"")
        buildConfigField("String", "LEGAL_OGRN", "\"$legalOgrn\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"$firebaseAppId\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"$firebaseApiKey\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$firebaseProjectId\"")
        buildConfigField("String", "FIREBASE_GCM_SENDER_ID", "\"$firebaseGcmSenderId\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.paho.mqtt)
    implementation(libs.firebase.messaging)
    implementation(libs.play.services.base)
    implementation(libs.androidx.webkit)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.okhttp.bom))
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
