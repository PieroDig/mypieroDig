plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.pierodig.sdocx"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.pierodig.sdocx"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Firma di debug finché non c'è una chiave di rilascio: l'APK è installabile a mano.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging { jniLibs { useLegacyPackaging = false } }
}

// Compila il motore Rust (native/sdocx-jni) per Android con cargo-ndk.
// Serve: rustup target add aarch64-linux-android x86_64-linux-android, cargo install cargo-ndk, NDK installato.
// Con -PskipRust la compilazione nativa viene saltata (le librerie devono già essere in src/main/jniLibs).
val buildRust by tasks.registering(Exec::class) {
    val crate = rootProject.file("native/sdocx-jni")
    workingDir = crate
    inputs.dir(crate.resolve("src"))
    inputs.file(crate.resolve("Cargo.toml"))
    inputs.file(crate.resolve("Cargo.lock"))
    outputs.dir(file("src/main/jniLibs"))
    commandLine(
        "cargo", "ndk",
        "-t", "arm64-v8a", "-t", "x86_64",
        "--platform", "26",
        "-o", file("src/main/jniLibs").absolutePath,
        "build", "--release", "--locked",
    )
}
if (!project.hasProperty("skipRust")) {
    tasks.named("preBuild") { dependsOn(buildRust) }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
