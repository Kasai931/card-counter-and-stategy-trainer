// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.compose.multiplatform) apply false
}
// Compose Desktop artifact for the OS and CPU Gradle runs on, such as "macos-arm64". The desktop
// app and the desktop tests need its skiko native library; installers are built per OS anyway.
val composeDesktopHost: String by extra(
    run {
        val os = System.getProperty("os.name").lowercase()
        val arch = if (System.getProperty("os.arch") in setOf("aarch64", "arm64")) "arm64" else "x64"
        when {
            os.startsWith("mac") -> "macos-$arch"
            os.startsWith("windows") -> "windows-$arch"
            else -> "linux-$arch"
        }
    }
)
