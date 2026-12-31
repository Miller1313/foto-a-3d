plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// En GitHub, el número de compilación es la versión y coincide con la etiqueta build-N.
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "com.miller.fotoa3d"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.miller.fotoa3d"
        minSdk = 29
        targetSdk = 34
        versionCode = buildNumber
        versionName = "1.$buildNumber"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    androidResources { noCompress += "onnx" }
    signingConfigs {
        create("release") {
            storeFile = file("release.keystore")
            storePassword = "fotoa3d123"
            keyAlias = "fotoa3d"
            keyPassword = "fotoa3d123"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

// La app usa la misma página y la misma IA que la web.
val copyWeb by tasks.registering(Copy::class) {
    from(rootProject.file("index.html"))
    from(rootProject.file("ia/profundidad.onnx"))
    into(file("src/main/assets"))
}
tasks.named("preBuild") { dependsOn(copyWeb) }

dependencies {
    implementation("androidx.core:core:1.13.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
}
