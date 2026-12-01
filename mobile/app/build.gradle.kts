import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("com.google.devtools.ksp") version "2.3.4"
}

android {
    namespace = "com.umbral.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.umbral.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // El emulador usa el host por defecto. Con adb reverse, usar -PumbralApiUrl=http://localhost:18088/.
        val apiUrl = providers.gradleProperty("umbralApiUrl")
            .orElse("http://10.0.2.2:8080/")
            .get()
            .trimEnd('/') + "/"
        val apiUri = URI(apiUrl)
        require(apiUri.scheme in listOf("http", "https") && apiUri.host != null &&
            apiUri.rawUserInfo == null && apiUri.rawQuery == null && apiUri.rawFragment == null) {
            "umbralApiUrl debe ser una URL HTTP(S) con host, sin credenciales, consulta ni fragmento."
        }
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
        buildConfigField("boolean", "USAR_DEMO", "false")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)   // collectAsStateWithLifecycle()
    implementation(libs.androidx.navigation.compose)          // NavHost por rol
    implementation(libs.androidx.datastore.preferences)       // sesion (token y rol)

    // API REST (Spring Boot): Retrofit + OkHttp + kotlinx.serialization
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Room con KSP
    val roomVersion = "2.8.3"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")
}
