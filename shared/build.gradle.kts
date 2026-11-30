import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Code shared by the Android app (:app) and the desktop app (:desktop): domain logic,
// counting systems, view models, Compose UI, theme and strings.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    // Lints the shared sources; :app lints them too through checkDependencies.
    alias(libs.plugins.android.lint)
}

// See settings.gradle.kts: the desktop target exists only when countingEdge.desktop=true.
val desktopEnabled = providers.gradleProperty("countingEdge.desktop").orNull.toBoolean()

kotlin {
    android {
        namespace = "com.vectorlogic.blackjackcounter.shared"
        compileSdk {
            version = release(36) {
                minorApiLevel = 1
            }
        }
        minSdk = 24
        // Compose resources (strings, drawables) are packaged as Android assets.
        androidResources {
            enable = true
        }
        withHostTest {}
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    if (desktopEnabled) {
        jvm("desktop") {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_17)
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.mp.runtime)
            implementation(libs.compose.mp.foundation)
            implementation(libs.compose.mp.ui)
            implementation(libs.compose.mp.ui.tooling.preview)
            implementation(libs.compose.mp.components.resources)
            implementation(libs.compose.mp.material3)
            implementation(libs.jetbrains.lifecycle.viewmodel.compose)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        if (desktopEnabled) {
            getByName("desktopTest").dependencies {
                // The skiko native library, which Compose resources use to read the system theme.
                val composeDesktopHost: String by rootProject.extra
                implementation("org.jetbrains.compose.desktop:desktop-jvm-$composeDesktopHost:${libs.versions.composeMultiplatform.get()}")
            }
        }
    }
}

compose.resources {
    packageOfResClass = "com.vectorlogic.blackjackcounter.resources"
}
