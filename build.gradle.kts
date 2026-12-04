plugins {
    alias(libs.plugins.android.application) apply false
    // AGP 9 provides Built-in Kotlin; declaring kotlin.android here aligns the Kotlin toolchain across Compose & KSP.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt.android) apply false
    alias(libs.plugins.room) apply false
}
