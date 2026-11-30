import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// The Windows and macOS app: a window around the shared Compose UI, with saves in the user's
// app-data folder. Only included when countingEdge.desktop=true (see settings.gradle.kts).
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val composeDesktopHost: String by rootProject.extra

dependencies {
    implementation(project(":shared"))
    // Compose for Desktop with the skiko native library for the OS building the app.
    implementation("org.jetbrains.compose.desktop:desktop-jvm-$composeDesktopHost:${libs.versions.composeMultiplatform.get()}")
    implementation(libs.compose.mp.material3)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.compose.mp.ui.test)
}

// The installers carry the Android app's versionName, so one release number covers both. Read
// from app/build.gradle.kts the same way scripts/publish-release.sh and F-Droid read it.
val appVersionName: String = rootProject.file("app/build.gradle.kts").readLines().firstNotNullOf { line ->
    Regex("""^\s*versionName\s*=\s*"([^"]+)"\s*$""").find(line)?.groupValues?.get(1)
}

compose.desktop {
    application {
        mainClass = "com.vectorlogic.blackjackcounter.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi)
            // Beyond the default java.base/java.desktop: jdeps on the runtime classpath also lists
            // jdk.unsupported (sun.misc.Unsafe) and java.instrument (kotlinx-coroutines).
            modules("java.instrument", "jdk.unsupported")
            packageName = "Counting Edge"
            packageVersion = appVersionName
            description = "Blackjack card counting trainer"
            vendor = "vectorlogic-dev"
            copyright = "Copyright 2026 vectorlogic-dev. Apache License 2.0."

            macOS {
                bundleID = "com.vectorlogic.countingedge"
                appCategory = "public.app-category.education"
                iconFile.set(project.file("icons/CountingEdge.icns"))
            }
            windows {
                // Fixed for the app's lifetime: Windows Installer uses it to upgrade in place.
                upgradeUuid = "575D2129-A29D-4E68-B8D7-2B2E51B0F112"
                // Installs under the user's profile, so no administrator rights are needed.
                perUserInstall = true
                menuGroup = "Counting Edge"
                shortcut = true
                iconFile.set(project.file("icons/CountingEdge.ico"))
            }
        }
    }
}
