plugins {
    // No `kotlin.android` here either: AGP 9 brings its own Kotlin support.
    // And no version on this one: AGP is already on the build's classpath because `:app`
    // applies it, and asking for it again with a version is an error rather than a no-op.
    id("com.android.test")
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "cz.olda.doday.baselineprofile"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        minSdk = 29
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The app this drives. Everything it profiles belongs to :app; this module is the driver.
    targetProjectPath = ":app"
}

baselineProfile {
    // Olda's phone, not an emulator: it is the device the numbers in the spec were measured on.
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}

/** Where `adb` lives, from the environment or from `local.properties`. Same reading as `:app`. */
val adbPath: Provider<String> = providers.environmentVariable("ANDROID_HOME")
    .orElse(providers.environmentVariable("ANDROID_SDK_ROOT"))
    .orElse(
        providers.provider {
            val local = rootProject.file("local.properties")
            if (!local.exists()) null
            else local.readLines().firstOrNull { it.startsWith("sdk.dir=") }
                ?.removePrefix("sdk.dir=")?.replace("\\\\", "\\")?.replace("\\:", ":")
        },
    )
    .map { "$it/platform-tools/adb" + if (System.getProperty("os.name").startsWith("Windows")) ".exe" else "" }

/**
 * Unlock the phone before the generation run.
 *
 * `:app` has this for its own device tests and it is keyed to that project's tasks, so this
 * module's run would get none of it. A generation run is minutes of driving the app with nobody
 * touching the screen, which is exactly when this phone dozes — and a run that dozed half way
 * through writes a profile of the lock screen.
 */
val wakeTheDevice = tasks.register<Exec>("wakeTheDevice") {
    description = "Wakes the connected device so its screen is on while the profile is collected."
    commandLine(adbPath.get(), "shell", "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard")
    isIgnoreExitValue = true
}

tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }
    .configureEach { dependsOn(wakeTheDevice) }

// Last thing before the run, not merely somewhere before it: the installs take long enough for
// the phone to doze again, which is the lesson `:app` learned the same way.
wakeTheDevice.configure { mustRunAfter(tasks.matching { it.name.startsWith("install") }) }
