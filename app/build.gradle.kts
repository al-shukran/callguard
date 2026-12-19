plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

android {
    namespace = "com.callguard"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.callguard"
        minSdk = 29
        targetSdk = 37
        versionCode = 3
        versionName = "0.2.0"
    }

    // Release signing material never lives in the repo. CI exports the four variables below. When they are absent
    // (a laptop build) the release APK is left unsigned (app-release-unsigned.apk), never signed with the debug key.
    val releaseKeystore = providers.environmentVariable("CALLGUARD_KEYSTORE")
    val signedForRelease = releaseKeystore.isPresent

    signingConfigs {
        if (signedForRelease) {
            create("release") {
                storeFile = file(releaseKeystore.get())
                storePassword = providers.environmentVariable("CALLGUARD_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("CALLGUARD_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("CALLGUARD_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (signedForRelease) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        // Compose screens need real resources and a manifest under Robolectric.
        unitTests.isIncludeAndroidResources = true
    }
}

ktlint {
    version.set(libs.versions.ktlint.get())
    android.set(false)
}

// detekt 2.x (coordinates dev.detekt, the successor of io.gitlab.arturbosch.detekt). The 1.23.x line bundles
// Kotlin 2.0's shaded IntelliJ JavaVersion, which throws IllegalArgumentException on java.runtime.version "25.x",
// so it cannot analyse on the JDK 25 that AGP 9 / Android Studio ship. Config is the stock generated default.
detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    baseline = rootProject.file("config/detekt/baseline.xml")
    source.setFrom(
        files(
            "src/main/java",
            "src/test/java",
            "src/androidTest/java",
        ),
    )
}

// detekt defaults its analysis target to the running JDK, which is newer than the bytecode this app compiles to.
val detektJvmTarget = "17"

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    jvmTarget = detektJvmTarget
    parallel = true
}

tasks.withType<dev.detekt.gradle.DetektCreateBaselineTask>().configureEach {
    jvmTarget = detektJvmTarget
}

// Robolectric would download its android-all JAR itself, outside dependency verification. Gradle resolves it
// instead, so the checksum in gradle/verification-metadata.xml is checked, and Robolectric runs offline.
val robolectricRuntime: Configuration by configurations.creating {
    isTransitive = false
}
val robolectricRuntimeDir = layout.buildDirectory.dir("robolectric-runtime")
val syncRobolectricRuntime by tasks.registering(Sync::class) {
    from(robolectricRuntime)
    into(robolectricRuntimeDir)
}

tasks.withType<Test>().configureEach {
    dependsOn(syncRobolectricRuntime)
    inputs.files(robolectricRuntime).withPropertyName("robolectricRuntime").withPathSensitivity(PathSensitivity.NAME_ONLY)
    // DependencyVerificationTest reads these files, so a change to them must run the tests again.
    inputs
        .files(
            rootProject.file("gradle/verification-metadata.xml"),
            rootProject.file("gradle/wrapper/gradle-wrapper.properties"),
        ).withPropertyName("verificationFiles")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", robolectricRuntimeDir.get().asFile.absolutePath)
}

dependencies {
    robolectricRuntime(libs.robolectric.android.all)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
