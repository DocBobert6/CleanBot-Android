plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.muse.cleanbot"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.muse.cleanbot"
        minSdk = 31
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0-build1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Unit tests run under Robolectric and need the real manifest,
    // resources, and assets (the startup test launches the activity
    // and the never-remove guard reads a bundled JSON asset). AGP's
    // default for this flag is false, and without it Robolectric runs
    // against a synthetic default manifest (package
    // org.robolectric.default): assets throw FileNotFoundException and
    // ActivityScenario cannot resolve the activity.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    // Shizuku client library, Maven Central, pinned at 13.1.0.
    // 13.1.0 is the newest version with a public Shizuku.newProcess:
    // 13.1.1 through 13.1.5 made it private (verified against the
    // published AARs), which breaks runShell below — CI proved it.
    // Do not upgrade past 13.1.0 without rewriting runShell.
    // The server app itself is NOT bundled: it is a separate app
    // with its own signature and must be installed separately
    // (thedjchi Shizuku 13.7.0 for Android 17).
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.junit.ext)
    testImplementation(libs.androidx.espresso.core)
    testImplementation(libs.robolectric)
}
