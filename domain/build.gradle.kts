// Pure Kotlin/JVM module: no Android dependency, so the matching engine is
// unit-testable in milliseconds and reusable (e.g. a desktop/CLI tool later).
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.javax.inject)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
