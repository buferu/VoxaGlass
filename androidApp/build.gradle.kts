plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "app.voxaglass"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.voxaglass"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.4.0-rc.1"
        ndk { abiFilters += providers.gradleProperty("onlyAbi").orNull?.let { listOf(it) }
            ?: listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        System.getenv("VOXA_STORE")?.let { path ->
            create("studio") {
                storeFile = file(path)
                storePassword = System.getenv("VOXA_PASSWORD")
                keyAlias = "voxaglass"
                keyPassword = storePassword
            }
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("studio")
        }
        debug { applicationIdSuffix = ".debug" }
    }
    sourceSets["main"].assets.srcDirs("../catalog/studio", "../catalog/previews", "../catalog/samples")
    buildFeatures { compose = true; buildConfig = true }
    bundle { language { enableSplit = false } }
    androidResources { noCompress += "onnx" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
    reportsDestination = layout.buildDirectory.dir("compose-reports")
    metricsDestination = layout.buildDirectory.dir("compose-metrics")
}
dependencies {
    implementation(project(":shared"))
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.media3:media3-session:1.6.1")
    implementation("androidx.media3:media3-exoplayer:1.6.1")
    implementation("de.sciss:jump3r:1.0.5")
    implementation("androidx.sqlite:sqlite-bundled:2.5.1")
    implementation(files("libs/sherpa.aar"))
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.05.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
