import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val secretsFile = rootProject.file("secrets.properties")
val secrets = Properties().apply {
    if (secretsFile.exists()) {
        secretsFile.inputStream().use(::load)
    }
}

fun secretOrDefault(key: String, debugDefault: String): String {
    val fromFile = secrets.getProperty(key)?.trim().orEmpty()
    if (fromFile.isNotEmpty()) {
        return fromFile
    }
    return debugDefault
}

fun quoteForBuildConfig(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

android {
    namespace = "com.kelin.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kelin.app"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-a0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Local-only defaults so Debug can start without secrets.properties.
            // Not production keys. Prefer secrets.properties when present.
            buildConfigField(
                "String",
                "API_BASE_URL",
                quoteForBuildConfig(secretOrDefault("API_BASE_URL", "http://10.0.2.2:8000")),
            )
            buildConfigField(
                "String",
                "SUPABASE_URL",
                quoteForBuildConfig(
                    secretOrDefault("SUPABASE_URL", "https://example.supabase.co"),
                ),
            )
            buildConfigField(
                "String",
                "SUPABASE_ANON_KEY",
                quoteForBuildConfig(
                    secretOrDefault("SUPABASE_ANON_KEY", "debug-anon-key-not-for-production"),
                ),
            )
            buildConfigField(
                "String",
                "APP_ENV",
                quoteForBuildConfig(secretOrDefault("APP_ENV", "dev")),
            )
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Release never invents secrets. Empty / REPLACE_WITH_ → runtime error page.
            buildConfigField(
                "String",
                "API_BASE_URL",
                quoteForBuildConfig(secrets.getProperty("API_BASE_URL").orEmpty().trim()),
            )
            buildConfigField(
                "String",
                "SUPABASE_URL",
                quoteForBuildConfig(secrets.getProperty("SUPABASE_URL").orEmpty().trim()),
            )
            buildConfigField(
                "String",
                "SUPABASE_ANON_KEY",
                quoteForBuildConfig(secrets.getProperty("SUPABASE_ANON_KEY").orEmpty().trim()),
            )
            buildConfigField(
                "String",
                "APP_ENV",
                quoteForBuildConfig(
                    secrets.getProperty("APP_ENV")?.trim().takeUnless { it.isNullOrEmpty() }
                        ?: "prod",
                ),
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        noCompress += listOf("glb")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okhttp)
    implementation(libs.filament.android)
    implementation(libs.filament.gltfio.android)
    implementation(libs.filament.utils.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
