import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Assinatura de publicação: keystore.properties fica fora do git (storeFile, storePassword, keyAlias, keyPassword)
val keystore = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

android {
    namespace = "com.unbora.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.unbora.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 103
        versionName = "2.1.1"
        buildConfigField("String", "API_URL", "\"${providers.gradleProperty("unbora.apiUrl").getOrElse("https://api.unbora.com.br/")}\"")
        // cliente "web" do Google Cloud, o mesmo do site; é público
        buildConfigField("String", "GOOGLE_CLIENT_ID", "\"${providers.gradleProperty("unbora.googleClientId").getOrElse("133234893176-j1u7phtjse1usa5i38vm9tnk0lifqigc.apps.googleusercontent.com")}\"")
        // número público do app no painel da Meta; sem ele o Instagram recusa a figurinha
        buildConfigField("String", "META_APP_ID", "\"${providers.gradleProperty("unbora.metaAppId").getOrElse("")}\"")
    }

    signingConfigs {
        if (!keystore.isEmpty) {
            create("release") {
                storeFile = rootProject.file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources { localeFilters += listOf("en", "pt", "pt-rBR", "es", "fr", "de", "it", "ja", "ko", "zh-rCN", "ar") }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.navigation.suite)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.datastore)
    implementation(libs.splash)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.credentials)
    implementation(libs.credentials.play)
    implementation(libs.googleid)
    implementation(libs.sentry)
}
