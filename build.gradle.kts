// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Optional: build outside the synced project folder (Windows sync clients lock files in build/).
// Set NOISEMONITOR_BUILD_DIR, e.g. C:\Users\User\AppData\Local\Temp\noisemonitor-build
System.getenv("NOISEMONITOR_BUILD_DIR")?.takeIf { it.isNotBlank() }?.let { dir ->
    allprojects { layout.buildDirectory.set(file("$dir/${project.name}")) }
}
