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

compose.desktop {
    application {
        mainClass = "com.vectorlogic.blackjackcounter.desktop.MainKt"
    }
}
