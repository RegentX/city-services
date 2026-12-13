// Чистый Kotlin (JVM): импорт Android SDK здесь не скомпилируется (ADR-008)
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(jdkVersion = 21)
}

dependencies {
    // api: доменные интерфейсы отдают Flow и StateFlow
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
