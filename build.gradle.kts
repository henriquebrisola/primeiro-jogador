plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Keep Gradle build outputs outside cloud-synced folders (e.g., Google Drive)
// to prevent file-locking errors on Windows during compilation.
allprojects {
    layout.buildDirectory.set(
        file("${System.getProperty("user.home")}/.gradle-builds/${rootProject.name}/${project.name}")
    )
}
