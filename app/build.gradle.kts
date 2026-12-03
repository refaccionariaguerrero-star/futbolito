import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Leer configuración local y credenciales de firma Release desde local.properties (excluido de Git)
val localProps = Properties().apply {
    val lpFile = rootProject.file("local.properties")
    if (lpFile.exists()) {
        lpFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.futbolito.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.futbolito.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"

        // Repositorio público de GitHub para auto-actualizaciones y enlace directo
        buildConfigField("String", "GITHUB_OWNER", "\"refaccionariaguerrero-star\"")
        buildConfigField("String", "GITHUB_REPO", "\"futbolito\"")
        // URL por defecto del servidor WebSocket 1 vs 1 en Render.com (editable en la app)
        buildConfigField("String", "DEFAULT_MATCH_SERVER", "\"wss://futbolito-server.onrender.com\"")
    }

    signingConfigs {
        create("release") {
            val storePath = localProps.getProperty("FUTBOLITO_STORE_FILE", "")
            if (storePath.isNotBlank()) {
                storeFile = rootProject.file(storePath)
                storePassword = localProps.getProperty("FUTBOLITO_STORE_PASSWORD", "")
                keyAlias = localProps.getProperty("FUTBOLITO_KEY_ALIAS", "futbolito")
                keyPassword = localProps.getProperty("FUTBOLITO_KEY_PASSWORD", "")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val hasReleaseKey = localProps.getProperty("FUTBOLITO_STORE_FILE", "").isNotBlank()
            signingConfig = if (hasReleaseKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        aidl = false
        buildConfig = true
        shaders = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")

    // Cliente WebSocket ligero para salas 1 vs 1 en tiempo real
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation(libs.junit)
}

