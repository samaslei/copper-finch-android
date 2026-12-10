import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Release signing reads the team's upload key from keystore.properties (git-ignored) or
// AKADI_* environment variables. Nothing secret is stored in the repository.
val keystore = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun signingValue(key: String, env: String): String? = keystore.getProperty(key) ?: System.getenv(env)

android {
    namespace = "com.akadi.studenthub"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.akadi.studenthub"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "ACN.01.0.001"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Supabase Auth for email sign-in. The publishable key is public, but the values stay out of git:
        // pass -Pakadi.supabaseUrl=… -Pakadi.supabaseKey=… or set AKADI_SUPABASE_URL / AKADI_SUPABASE_KEY.
        val supabaseUrl = (findProperty("akadi.supabaseUrl") as String? ?: System.getenv("AKADI_SUPABASE_URL")).orEmpty().trimEnd('/')
        require(supabaseUrl.isEmpty() || supabaseUrl.startsWith("https://")) { "Supabase URL must use https" }
        val supabaseKey = (findProperty("akadi.supabaseKey") as String? ?: System.getenv("AKADI_SUPABASE_KEY")).orEmpty()
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_KEY", "\"$supabaseKey\"")
        // Copper Finch API for sync and account deletion (-Pakadi.apiUrl=… or AKADI_API_URL).
        val apiUrl = (findProperty("akadi.apiUrl") as String? ?: System.getenv("AKADI_API_URL")).orEmpty().trimEnd('/')
        require(apiUrl.isEmpty() || apiUrl.startsWith("https://")) { "API URL must use https" }
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
    }

    signingConfigs {
        signingValue("storeFile", "AKADI_STORE_FILE")?.let { path ->
            create("release") {
                storeFile = rootProject.file(path)
                storePassword = signingValue("storePassword", "AKADI_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "AKADI_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "AKADI_KEY_PASSWORD")
                if (path.endsWith(".p12")) storeType = "pkcs12"
            }
        }
    }

    buildTypes {
        release {
            // Unsigned when no key is configured, so builds work without the team's key.
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

room {
    // Exported schemas are committed so every database version can be migration-tested.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // room-testing's schema reader needs 1.8.x; the app otherwise resolves 1.7.3 and tests share its classpath.
    constraints { implementation(libs.kotlinx.serialization.core) }
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.kotlinx.serialization.json)
    ksp(libs.androidx.room.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
