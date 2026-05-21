plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.plugin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.quantcheck"
    compileSdk = 36

    val kakaoNativeAppKey = (findProperty("QUANTCHECK_KAKAO_NATIVE_APP_KEY") ?: "e2ea70674656142f7fb332b0d00c4b33").toString()

    defaultConfig {
        applicationId = "app.quantcheck"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "BASE_URL", "\"${findProperty("QUANTCHECK_BASE_URL") ?: "http://10.0.2.2:8080/api/v1/"}\"")
        buildConfigField("String", "GOOGLE_ANDROID_CLIENT_ID", "\"${findProperty("QUANTCHECK_GOOGLE_ANDROID_CLIENT_ID") ?: "1043079409114-0jct9ucbga8n179f6ljj3tuko9ud0j1m.apps.googleusercontent.com"}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${findProperty("QUANTCHECK_GOOGLE_WEB_CLIENT_ID") ?: "1043079409114-gpmn3hmpik462ommf2h4lgbhae52f84c.apps.googleusercontent.com"}\"")
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", "\"$kakaoNativeAppKey\"")
        manifestPlaceholders["KAKAO_REDIRECT_SCHEME"] = "kakao$kakaoNativeAppKey"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.kakao.user)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
