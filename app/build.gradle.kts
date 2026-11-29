plugins {
    id("com.android.application")
    // AGP 9: Kotlin built-in — plugin org.jetbrains.kotlin.android
    // tidak lagi diterapkan di modul (dilarang sejak AGP 9.0).
}

android {
    namespace = "id.tasirin.tempmail"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.tasirin.tempmail"
        minSdk = 26
        targetSdk = 35
        versionCode = 42
        versionName = "0.12.10"
    }

    signingConfigs {
        create("release") {
            val storeFileProp = project.findProperty("storeFile") as String?
            if (storeFileProp != null) {
                storeFile = file(storeFileProp)
                // Kata sandi dari properti -P atau environment
                // (issue #191): CI memakai env supaya secret tidak
                // tampil sebagai argumen proses Gradle.
                storePassword = (project.findProperty("storePassword") as String?)
                    ?: System.getenv("STORE_PASSWORD")
                keyAlias = project.findProperty("keyAlias") as String?
                keyPassword = (project.findProperty("keyPassword") as String?)
                    ?: System.getenv("KEY_PASSWORD")
                    ?: System.getenv("STORE_PASSWORD")
                // Keystore proyek berformat PKCS12 (dibuat dengan OpenSSL,
                // tersimpan sebagai secret GitHub — tidak pernah di repo).
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Tanda tangan hanya bila properti keystore diberikan (CI rilis).
            // Tanpa itu assembleRelease menghasilkan APK tanpa tanda tangan.
            if (project.findProperty("storeFile") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // AGP 9 built-in Kotlin: kotlinOptions diganti compilerOptions.
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

dependencies {
    // Hanya yang benar-benar dipakai kode/layout (issue #15): appcompat.
    // core-ktx dan material pernah terdaftar tanpa satu pun pemakaian.
    implementation("androidx.appcompat:appcompat:1.8.0")

    testImplementation("junit:junit:4.13.2")
}
