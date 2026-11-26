import java.util.Properties

plugins {
    // No `kotlin.android`: AGP 9 has built-in Kotlin support and applying it is a hard error.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "cz.olda.doday"
    compileSdk = 37
    // Compose 1.13 (BOM 2026.11.01) requires compiling against 37.1 or later.
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "cz.olda.doday"
        minSdk = 29
        targetSdk = 36
        versionCode = 3
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Release signing reads root-level `keystore.properties` (git-ignored):
    //   storeFile=/path/to/release.jks
    //   storePassword=...
    //   keyAlias=...
    //   keyPassword=...
    val keystoreProps = Properties().apply {
        rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    val hasReleaseKey = keystoreProps.getProperty("storeFile") != null

    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Without a release key (e.g. CI), fall back to the debug key so the APK is still installable.
            signingConfig = signingConfigs.getByName(if (hasReleaseKey) "release" else "debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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

    // One copy of the test fakes for both the JVM tests and the device tests. Without this
    // FakeEventSource would have to be duplicated, or live in the app that ships.
    sourceSets {
        getByName("test").kotlin.srcDir("src/sharedTest/java")
        getByName("androidTest").kotlin.srcDir("src/sharedTest/java")
    }

    // Animations off for the run, so a test never waits on one. The runner is meant to put
    // them back and does not when a run fails, which is what `restoreDeviceAnimations` below
    // is for — this phone was left with "Remove animations" quietly on for a day.
    testOptions {
        animationsDisabled = true
    }

    androidResources {
        localeFilters += listOf("cs")
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/*.version",
                "/META-INF/com.android.tools/**",
                "/kotlin/**",
                "/DebugProbesKt.bin",
            )
        }
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.ui.text.ExperimentalTextApi",
        )
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))

    implementation(libs.androidx.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.text)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.graphics.shapes)

    debugImplementation(libs.androidx.compose.ui.tooling)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
}

/** Where `adb` lives, from the environment or from `local.properties`. */
val adbPath: Provider<String> = providers.environmentVariable("ANDROID_HOME")
    .orElse(providers.environmentVariable("ANDROID_SDK_ROOT"))
    .orElse(
        providers.provider {
            val local = rootProject.file("local.properties")
            if (!local.exists()) null
            else local.readLines().firstOrNull { it.startsWith("sdk.dir=") }
                // local.properties is a Java properties file: backslashes and colons in the
                // Windows path arrive escaped.
                ?.removePrefix("sdk.dir=")?.replace("\\\\", "\\")?.replace("\\:", ":")
        },
    )
    .map { "$it/platform-tools/adb" + if (System.getProperty("os.name").startsWith("Windows")) ".exe" else "" }

/**
 * Wake the phone before any device test runs.
 *
 * A sleeping phone never resumes the activity the Compose test rule launches, so the tests
 * fail with "no compose hierarchies found" — 42 of 48 with the screen off, none with it on.
 * That cost a day of blaming the device's temperature, the test runner and our own tests, so
 * it is wired into the build rather than written down somewhere to remember.
 *
 * A phone with a PIN on the lock screen will still need unlocking by hand: `dismiss-keyguard`
 * can raise the prompt, not answer it.
 */
val wakeTheDevice = tasks.register<Exec>("wakeTheDevice") {
    description = "Wakes the connected device so its screen is on while the tests run."
    commandLine(
        adbPath.get(),
        "shell",
        // Waking it once is not enough: the phone dozes again part way through a run and every
        // test after that finds no composition. So this leaves a nudger behind - a wake every
        // twenty seconds for four minutes, which outlives the longest run here and then stops
        // by itself. It touches no setting of Olda's and leaves nothing to put back, unlike
        // `screen_off_timeout`, which cannot be restored because `settings get` fails when its
        // output is redirected to a file.
        "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard; " +
            "nohup sh -c 'for i in 1 2 3 4 5 6 7 8 9 10 11 12; " +
            "do input keyevent KEYCODE_WAKEUP; sleep 20; done' >/dev/null 2>&1 &",
    )
    // No device attached is the build's problem to report, not this task's.
    isIgnoreExitValue = true
}

tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }
    .configureEach { dependsOn(wakeTheDevice) }

// Last thing before the tests, not merely somewhere before them: `dependsOn` alone let Gradle
// wake the phone and then spend the installs' worth of minutes not touching it, which was long
// enough for it to doze off again.
wakeTheDevice.configure { mustRunAfter(tasks.matching { it.name.startsWith("install") }) }

/**
 * Put the phone's animations back after a device-test run.
 *
 * `testOptions.animationsDisabled` turns the three animation scales off and is meant to restore
 * them; a run that fails or is interrupted does not, and the phone is left with "Remove
 * animations" quietly on — which happened here for long enough that the app's motion was being
 * judged with the motion switched off.
 *
 * It restores the Android default of 1. A phone deliberately set to something else will need
 * setting again. Nothing else needs undoing: `wakeTheDevice` changes no setting.
 */
val restoreDeviceSettings = tasks.register<Exec>("restoreDeviceSettings") {
    description = "Puts the device's animation scales back after the tests."
    commandLine(
        adbPath.get(),
        "shell",
        "settings put global window_animation_scale 1; " +
            "settings put global transition_animation_scale 1; " +
            "settings put global animator_duration_scale 1",
    )
    isIgnoreExitValue = true
}

tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }
    .configureEach { finalizedBy(restoreDeviceSettings) }
