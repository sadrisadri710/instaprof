import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

/** Öncelik: ortam değişkeni > local.properties > gradle.properties */
fun config(name: String, env: String): String =
    providers.environmentVariable(env).orNull
        ?: localProperties.getProperty(name)
        ?: providers.gradleProperty(name).orNull
        ?: ""

android {
    namespace = "com.profins.core.network"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 26
        buildConfigField("String", "META_APP_ID", "\"${config("profins.metaAppId", "PROFINS_META_APP_ID")}\"")
        buildConfigField("String", "INSTAGRAM_APP_ID", "\"${config("profins.instagramAppId", "PROFINS_INSTAGRAM_APP_ID")}\"")
        buildConfigField("String", "BACKEND_URL", "\"${config("profins.backendUrl", "PROFINS_BACKEND_URL")}\"")
        buildConfigField("String", "GRAPH_API_VERSION", "\"${config("profins.graphApiVersion", "PROFINS_GRAPH_API_VERSION")}\"")
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:domain"))
    api(libs.okhttp)
    api(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp.logging)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
