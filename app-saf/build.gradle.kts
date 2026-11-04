import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

fun secret(name: String, defaultValue: String = ""): String {
    val localSecretsFile = rootProject.file("local.secrets.properties")
    val localSecrets = Properties().apply {
        if (localSecretsFile.exists()) {
            localSecretsFile.inputStream().use { load(it) }
        }
    }
    return System.getenv(name)?.takeIf(String::isNotBlank)
        ?: localSecrets.getProperty(name)?.takeIf(String::isNotBlank)
        ?: providers.gradleProperty(name).orNull?.takeIf(String::isNotBlank)
        ?: defaultValue
}

android {
    namespace = "com.sunmi.tapro.taplink.demo"
    compileSdk = Integer.parseInt(libs.versions.compileSdk.get())

    defaultConfig {
        applicationId = "com.sunmi.taplink.saf"
        minSdk = Integer.parseInt(libs.versions.minSdk.get())
        targetSdk = Integer.parseInt(libs.versions.compileSdk.get())
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "PROD_CLOUD_BASE_URL", "\"${secret("PROD_CLOUD_BASE_URL", "https://open.sunbay.us")}\"")
        buildConfigField("String", "PROD_CLOUD_API_KEY", "\"${secret("PROD_CLOUD_API_KEY")}\"")
        buildConfigField("String", "PROD_CLOUD_APP_ID", "\"${secret("PROD_CLOUD_APP_ID")}\"")
        buildConfigField("String", "PROD_CLOUD_NOTIFY_URL", "\"${secret("PROD_CLOUD_NOTIFY_URL")}\"")
        buildConfigField("String", "PROD_CLOUD_TERMINAL_EVENT_NOTIFY_URL", "\"${secret("PROD_CLOUD_TERMINAL_EVENT_NOTIFY_URL")}\"")
        buildConfigField("String", "PROD_WEBHOOK_KEY", "\"${secret("PROD_WEBHOOK_KEY")}\"")
        buildConfigField("String", "PROD_SDK_APP_ID", "\"${secret("PROD_SDK_APP_ID")}\"")
        buildConfigField("String", "PROD_SDK_MERCHANT_ID", "\"${secret("PROD_SDK_MERCHANT_ID")}\"")
        buildConfigField("String", "PROD_SDK_AUTH_KEY", "\"${secret("PROD_SDK_AUTH_KEY")}\"")
        buildConfigField("String", "PROD_CLOUD_TERMINAL_SN", "\"${secret("PROD_CLOUD_TERMINAL_SN")}\"")

        buildConfigField("String", "UAT_CLOUD_BASE_URL", "\"${secret("UAT_CLOUD_BASE_URL", "https://open.sunbay-uat.us")}\"")
        buildConfigField("String", "UAT_CLOUD_API_KEY", "\"${secret("UAT_CLOUD_API_KEY")}\"")
        buildConfigField("String", "UAT_CLOUD_APP_ID", "\"${secret("UAT_CLOUD_APP_ID")}\"")
        buildConfigField("String", "UAT_CLOUD_NOTIFY_URL", "\"${secret("UAT_CLOUD_NOTIFY_URL")}\"")
        buildConfigField("String", "UAT_CLOUD_TERMINAL_EVENT_NOTIFY_URL", "\"${secret("UAT_CLOUD_TERMINAL_EVENT_NOTIFY_URL")}\"")
        buildConfigField("String", "UAT_SDK_APP_ID", "\"${secret("UAT_SDK_APP_ID")}\"")
        buildConfigField("String", "UAT_SDK_MERCHANT_ID", "\"${secret("UAT_SDK_MERCHANT_ID")}\"")
        buildConfigField("String", "UAT_SDK_AUTH_KEY", "\"${secret("UAT_SDK_AUTH_KEY")}\"")
        buildConfigField("String", "UAT_CLOUD_TERMINAL_SN", "\"${secret("UAT_CLOUD_TERMINAL_SN")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        buildConfig = true
        aidl = true
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.15"
    }

    packaging {
        resources {
            excludes += "/META-INF/DEPENDENCIES"
        }

        sourceSets {
            getByName("main") {
                java.srcDir("../app-compose/src/main/java")
                res.setSrcDirs(listOf("../app-compose/src/main/res"))
            }
        }
    }
}

dependencies {
    // The SAF demo consumes the shared payment service abstraction (Taplink SDK wrapper).
    implementation(project(":lib_service"))

    // Android core libraries
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.jackson.databind)
    implementation(libs.jackson.module.kotlin)
    implementation(libs.billing)

    // Kotlin coroutines
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    // Lifecycle
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation("androidx.compose.material3:material3-window-size-class:1.2.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3.material3)

    // Compose Navigation
    implementation("androidx.navigation:navigation-compose:2.8.5")

    // Compose ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.2")

    // Compose debugging
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Test
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit.v112)
    androidTestImplementation(libs.androidx.espresso.core.v330)

    // CameraX + ZXing runtime deps required by the Taplink SDK's built-in QR
    // scanner (used by LAN QR connect), consumed as an AAR without transitive POM.
    implementation("androidx.camera:camera-core:1.3.4")
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("com.google.zxing:core:3.5.3")

    implementation("org.java-websocket:Java-WebSocket:1.5.3")
    implementation("com.github.mik3y:usb-serial-for-android:3.9.0")
    implementation("com.google.code.gson:gson:2.13.1")
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
}
