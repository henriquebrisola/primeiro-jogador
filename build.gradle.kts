plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Keep Gradle build outputs outside cloud-synced folders (e.g., Google Drive)
// while staying on the same drive root as the project to prevent Windows
// cross-drive relativize errors during signed bundle generation.
val userHomeDir = file(System.getProperty("user.home"))
val projectDriveRoot = rootProject.projectDir.toPath().root
val userHomeDriveRoot = userHomeDir.toPath().root
val gradleBuildsBase = if (projectDriveRoot != null && projectDriveRoot != userHomeDriveRoot) {
    projectDriveRoot.resolve(".gradle-builds").toFile()
} else {
    file("$userHomeDir/.gradle-builds")
}

allprojects {
    layout.buildDirectory.set(
        file("$gradleBuildsBase/${rootProject.name}/${project.name}")
    )
}
