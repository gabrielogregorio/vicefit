import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

android {
    namespace = "app.vicefit"
    compileSdk = 36

    defaultConfig {
        // -PappId / -PappVersionCode build the same code under another id (used once to export the data of the 1.0 install)
        applicationId = providers.gradleProperty("appId").orNull ?: "app.vicefit"
        minSdk = 30
        targetSdk = 34
        versionCode = providers.gradleProperty("appVersionCode").orNull?.toInt() ?: 2
        versionName = "1.1.0"
    }

    // Release signing comes from the environment (CI secrets). Without it the APK is signed with the
    // local debug key: fine for sideloading, but each machine has its own, so updates need the same machine.
    val keystore = System.getenv("VICEFIT_KEYSTORE")?.let(::file)?.takeIf { it.exists() }
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = keystore
                storePassword = System.getenv("VICEFIT_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("VICEFIT_KEY_ALIAS")
                keyPassword = System.getenv("VICEFIT_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    // screen tests run on the JVM with Robolectric: they need the app resources (fonts, sounds)
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric normally downloads the Android runtime jar by itself when the first test starts; on the CI runners that
        // download fails now and then and takes every screen test with it. Gradle resolves the jar instead (retries, build cache)
        // and Robolectric runs offline from that folder.
        unitTests.all { test ->
            test.dependsOn(copyRobolectricRuntime)
            test.systemProperty("robolectric.offline", "true")
            test.systemProperty("robolectric.dependency.dir", robolectricRuntimeDir.get().asFile.path)
        }
    }
}

/**
 * Android runtime jars Robolectric needs for the screen tests; the versions must match the Robolectric version in the dependencies. Android 14 is the sdk in `src/test/resources/robolectric.properties` (the tests run on it) and Android 15 is the newest one this Robolectric knows, which it uses to read the app's resources.
 */
val robolectricRuntimes = listOf("14-robolectric-10818077-i7", "15-robolectric-12650502-i7")
val robolectricRuntimeDir = layout.buildDirectory.dir("robolectric-runtime")
val copyRobolectricRuntime by tasks.registering(Copy::class) {
    // one configuration per jar: they are versions of the same module, so in a single configuration Gradle would keep only the newest
    robolectricRuntimes.forEach { version ->
        from(configurations.detachedConfiguration(dependencies.create("org.robolectric:android-all-instrumented:$version")).apply { isTransitive = false })
    }
    into(robolectricRuntimeDir)
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.09.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.wear.compose:compose-foundation:1.5.0")
    implementation("androidx.wear.compose:compose-material:1.5.0")
    implementation("androidx.wear.compose:compose-navigation:1.5.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    // bumping this means bumping robolectricRuntimes above
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
