plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "org.quietinterval.android"
    compileSdk {
        version = release(37)
    }
    defaultConfig {
        applicationId = "org.quietinterval.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "1.6.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":composeApp"))
    implementation(libs.activity.compose)
}
