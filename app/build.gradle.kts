import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

/**
 * Yükleme (upload) anahtarı depoda tutulmaz. Sırasıyla ortam değişkenleri (CI) veya depoya girmeyen
 * keystore.properties okunur. Hiçbiri yoksa release derlemesi imzasız çıkar.
 */
val signingValues: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use(::load) }
    fun value(key: String, env: String) = System.getenv(env)?.takeIf { it.isNotBlank() } ?: props.getProperty(key)
    val values = mapOf(
        "storeFile" to value("storeFile", "PROFINS_KEYSTORE_FILE"),
        "storePassword" to value("storePassword", "PROFINS_KEYSTORE_PASSWORD"),
        "keyAlias" to value("keyAlias", "PROFINS_KEY_ALIAS"),
        "keyPassword" to value("keyPassword", "PROFINS_KEY_PASSWORD"),
    )
    if (values.values.all { !it.isNullOrBlank() }) values.mapValues { it.value!! } else null
}

android {
    namespace = "com.profins.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.profins.app"
        minSdk = 26
        targetSdk = 36
        // CI etiketten (v1.2.3) ve çalıştırma numarasından üretir; yerelde 1.0.0 (1).
        versionCode = System.getenv("PROFINS_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("PROFINS_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signingValues != null) {
            create("upload") {
                storeFile = file(signingValues.getValue("storeFile"))
                storePassword = signingValues.getValue("storePassword")
                keyAlias = signingValues.getValue("keyAlias")
                keyPassword = signingValues.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions { unitTests.isIncludeAndroidResources = true }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/INDEX.LIST")
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(libs.androidx.profileinstaller)
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:download"))
    implementation(project(":feature:onboarding"))
    implementation(project(":feature:home"))
    implementation(project(":feature:search"))
    implementation(project(":feature:profile"))
    implementation(project(":feature:favorites"))
    implementation(project(":feature:downloads"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

// Mağaza ekran görüntüleri: ./gradlew :app:testDebugUnitTest --tests '*StoreScreenshots*' -Pprofins.screenshots=<klasör>
val screenshotDir = providers.gradleProperty("profins.screenshots").orNull
tasks.withType<Test>().configureEach {
    if (screenshotDir != null) {
        systemProperty("profins.screenshots", file(screenshotDir).absolutePath)
        outputs.upToDateWhen { false }
    }
}
