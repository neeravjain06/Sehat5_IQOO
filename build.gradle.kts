// AGP 9 compiles Kotlin itself (built-in Kotlin). Declaring the Kotlin plugin here
// only pins the Kotlin version it uses; the app module does not apply it.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
