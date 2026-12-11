import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.gymform.trainer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gymform.trainer"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        // Prevent AAPT from compressing the MediaPipe .task model bundle
        noCompress += "task"
    }
}

val poseModelFile = layout.projectDirectory.file("src/main/assets/pose_landmarker_lite.task").asFile
val poseModelUrl =
    "https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_lite/float16/1/pose_landmarker_lite.task"

tasks.register("downloadPoseModel") {
    description = "Downloads the MediaPipe Pose Landmarker Lite model if missing from assets."
    outputs.file(poseModelFile)
    onlyIf { !poseModelFile.exists() }
    doLast {
        poseModelFile.parentFile.mkdirs()
        logger.lifecycle("Downloading MediaPipe Pose Landmarker model to ${poseModelFile.absolutePath}...")
        URI(poseModelUrl).toURL().openStream().use { input ->
            poseModelFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        logger.lifecycle("Downloaded pose_landmarker_lite.task (${poseModelFile.length() / 1024} KB).")
    }
}

tasks.named("preBuild") {
    dependsOn("downloadPoseModel")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // CameraX
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // MediaPipe Pose Landmarker
    implementation(libs.mediapipe.tasks.vision)

    // Compose Runtime Permissions
    implementation(libs.accompanist.permissions)

    testImplementation(libs.junit)
}
