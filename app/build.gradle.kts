plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.soluna.weather"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.soluna.weather"
        minSdk = 26
        targetSdk = 35
        // Mỗi lượt dựng trên GitHub có số riêng và luôn lớn dần, để bản mới cài đè được lên bản cũ.
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
        versionCode = 3000 + run
        versionName = "3.0.$run"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        // Có khoá riêng (qua Secrets của GitHub) thì dùng khoá đó, không thì dùng khoá debug.
        // Các bản cài phải ký cùng một khoá thì mới cập nhật đè lên nhau được.
        create("soluna") {
            val keystorePath = System.getenv("SOLUNA_KEYSTORE_FILE")
            if (!keystorePath.isNullOrBlank()) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SOLUNA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SOLUNA_KEY_ALIAS")
                keyPassword = System.getenv("SOLUNA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Bản release chạy Compose mượt hơn hẳn bản debug. Chưa bật R8 vì Gson đọc model bằng phản chiếu.
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(
                if (System.getenv("SOLUNA_KEYSTORE_FILE").isNullOrBlank()) "debug" else "soluna"
            )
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

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    testOptions {
        // Kiểm thử phần tính toán nằm chung lớp với bộ nhớ đệm ảnh của Android
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
}
