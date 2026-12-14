@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.android.multiplatform)
}

kotlin {
    jvmToolchain(21)
    android {
        namespace = "org.quietinterval.shared"
        compileSdk {
            version = release(37)
        }
        minSdk = 26
        androidResources.enable = true
    }
    jvm("desktop")
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "QuietIntervalKit"
            isStatic = true
            binaryOption("bundleId", "org.quietinterval.kit")
        }
    }
    wasmJs {
        browser {
            commonWebpackConfig { outputFileName = "quiet-interval.js" }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.ui)
            implementation(libs.compose.foundation)
            implementation(libs.compose.resources)
            implementation(libs.compose.animation.core)
            implementation(libs.compose.material3)
            implementation(libs.kotlinx.coroutines)
            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization)
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        named("desktopMain").dependencies { implementation(compose.desktop.currentOs) }
        named("desktopTest").dependencies { implementation(libs.compose.ui.test) }

        androidMain.dependencies { implementation(libs.activity.compose) }
        wasmJsMain.dependencies { implementation(libs.kotlinx.browser) }
    }
}

compose.resources { packageOfResClass = "org.quietinterval.resources" }

compose.desktop {
    application {
        mainClass = "org.quietinterval.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Rpm)
            packageName = "Day Dial"
            packageVersion = "1.0.0"
            description = "A focus timer and private journal."
            vendor = "Quiet Interval contributors"
            modules("java.desktop", "java.logging", "jdk.unsupported", "jdk.accessibility")
            macOS {
                bundleID = "org.quietinterval.app"
                iconFile.set(project.file("icons/quiet.icns"))
            }
            windows { iconFile.set(project.file("icons/quiet.ico")) }
            linux {
                iconFile.set(project.file("icons/quiet.png"))
                debPackageVersion = "1.0.0"
                packageName = "quiet-interval"
            }
        }
    }
}

if (System.getProperty("os.name").startsWith("Mac")) {
    val nativeSource = layout.projectDirectory.file("src/desktopMain/native/QuietStatus.m")
    val nativeLibrary = layout.buildDirectory.file("quietNative/libquietstatus.dylib")
    val compileMacStatus by tasks.registering(Exec::class) {
        inputs.file(nativeSource)
        outputs.file(nativeLibrary)
        doFirst { nativeLibrary.get().asFile.parentFile.mkdirs() }
        val javaHome = System.getProperty("java.home")
        commandLine(
            "/usr/bin/clang", "-fobjc-arc", "-dynamiclib", "-mmacosx-version-min=13.0",
            "-I${javaHome}/include", "-I${javaHome}/include/darwin",
            "-framework", "AppKit", "-framework", "UserNotifications", "-framework", "Carbon",
            nativeSource.asFile, "-o", nativeLibrary.get().asFile,
        )
    }
    tasks.named<Copy>("desktopProcessResources") { from(compileMacStatus) }
}
