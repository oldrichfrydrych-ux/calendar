import java.util.Properties

plugins {
    // No `kotlin.android`: AGP 9 has built-in Kotlin support and applying it is a hard error.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // Consumes what :baselineprofile generates and bakes it into the release APK. It also
    // synthesises its own non-minified release variants for the generator to drive; nothing of
    // them is installed by `installRelease`.
    alias(libs.plugins.androidx.baselineprofile)
}

// Release signing reads root-level `keystore.properties` (git-ignored). See docs/signing.md for
// how the key is made, where it is kept and what happens if it is lost:
//   storeFile=C:/Users/Oldas/keys/doday-release.jks
//   storePassword=...
//   keyAlias=doday
//   keyPassword=...
val keystoreProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val hasReleaseKey = keystoreProps.getProperty("storeFile") != null

// A half-written file, or one pointing at a key that has been moved, used to fail deep inside the
// signing task with a message about a null password. Say which line is wrong, before anything is
// built — an APK signed with the wrong key cannot be installed over one signed with the right
// one, so this is worth stopping for.
if (hasReleaseKey) {
    val blank = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
        .filter { keystoreProps.getProperty(it).isNullOrBlank() }
    require(blank.isEmpty()) {
        "keystore.properties has no ${blank.joinToString(", ")} — see docs/signing.md"
    }
    val store = rootProject.file(keystoreProps.getProperty("storeFile"))
    require(store.exists()) {
        "keystore.properties points at ${store.absolutePath}, which is not there — see docs/signing.md"
    }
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
        versionCode = 7
        versionName = "0.5.0"
        testInstrumentationRunner = "cz.olda.doday.WakefulRunner"
    }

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
            // Whose Inbox this build reads. `InboxContract.DEFAULT_AUTHORITY` appends ".provider".
            buildConfigField("String", "TASK_APP_ID", "\"cz.olda.tasks\"")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // The same one the release build reads, and **not** `cz.olda.tasks.debug`: the task
            // app has no `applicationIdSuffix`, so it has one package name for both its build
            // types, and that one app is where Olda's real tasks are. A debug Do-day dialling
            // `.debug` reached an authority nothing was behind, and the resolver answered null
            // however right every address was. Giving the task app a suffix instead would rename
            // the package those tasks live in. `<queries>` names both ids and can stay as it is.
            buildConfigField("String", "TASK_APP_ID", "\"cz.olda.tasks\"")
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

    // Installs the baseline profile on first run. Already here transitively; explicit so the
    // version is ours and so the profile cannot silently stop being installed.
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    debugImplementation(libs.androidx.compose.ui.tooling)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
}

/**
 * Say out loud which key a release build is being signed with.
 *
 * Two debug-signed APKs reached a GitHub release before anyone noticed, and nothing in the build
 * output mentioned it. The fallback itself is deliberate — CI has no key, and an unsigned APK
 * installs nowhere — but it should never again be silent.
 */
tasks.matching { it.name == "assembleRelease" || it.name == "installRelease" }.configureEach {
    val signedWithTheRealKey = hasReleaseKey
    doFirst {
        println(
            if (signedWithTheRealKey) {
                "Signing the release with the key named in keystore.properties."
            } else {
                "No keystore.properties: signing the release with the DEBUG key. " +
                    "Fine for this phone, not for anyone else's."
            },
        )
    }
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
 * Unlock the phone before any device test runs.
 *
 * Staying awake through the run is `WakefulRunner`'s job; this is the half it cannot do. A
 * phone with a PIN on the lock screen will still need unlocking by hand, since `dismiss-keyguard`
 * can raise the prompt but not answer it.
 */
val wakeTheDevice = tasks.register<Exec>("wakeTheDevice") {
    description = "Wakes the connected device so its screen is on while the tests run."
    commandLine(
        adbPath.get(),
        "shell",
        // Staying awake for the length of the run is `WakefulRunner`'s job, from inside the test
        // APK, where it covers every test by construction. This is the part a runner cannot do:
        // a lock screen it has no permission to dismiss.
        "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard",
    )
    // No device attached is the build's problem to report, not this task's.
    isIgnoreExitValue = true
}

/**
 * Put the debug build on the phone with its calendar permissions already granted.
 *
 * Eighteen tests write to the real provider, and without access there is nothing for them to
 * test: they skipped themselves on every run, which is a safety net with a hole in it and no
 * sign of one. They could not ask for the access either — this phone refuses `pm grant` to the
 * shell, and refuses `UiAutomation.grantRuntimePermission` with it, because ColorOS does not
 * let the shell user hold `GRANT_RUNTIME_PERMISSIONS`. Both are tried in `TestCalendar.kt`.
 *
 * What it does allow is `install -g`, which grants at install time. The instrumentation task's
 * own install comes after this one and is an update, and an update keeps what was granted — so
 * the whole arrangement rests on `leaveApksInstalledAfterRun` in `gradle.properties`, without
 * which the run uninstalls the app at the end and the next one starts with nothing again.
 */
val grantTheCalendar = tasks.register<Exec>("grantTheCalendar") {
    description = "Installs the debug build with its runtime permissions granted."
    dependsOn("assembleDebug")
    val apk = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk")
    onlyIf { apk.get().asFile.exists() }
    commandLine(adbPath.get(), "install", "-r", "-g", apk.get().asFile.absolutePath)
    // A phone that will not take it is the test's problem to report, in the skip it writes.
    isIgnoreExitValue = true
}

tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }
    .configureEach { dependsOn(wakeTheDevice, grantTheCalendar) }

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
