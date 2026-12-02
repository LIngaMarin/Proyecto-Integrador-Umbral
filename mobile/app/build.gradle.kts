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

        // URL de la API REST de Spring Boot (nube). Para probar en local usar -PumbralApi=http://10.0.2.2:8080/ (10.0.2.2 = la PC desde el emulador).
        // En un celular real, cambiar por la IP de la PC en la red (ej. http://192.168.1.4:8080/).
        // Se puede cambiar sin tocar el proyecto con -PumbralApi=http://localhost:8080/ (por ejemplo, con "adb reverse").
        val apiUrl = providers.gradleProperty("umbralApi").orNull ?: "https://umbral-campus-api.onrender.com/"
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
        // Usa Spring Boot por defecto. La demo sin servidor se habilita con -PumbralDemo=true.
        buildConfigField("boolean", "USAR_DEMO", providers.gradleProperty("umbralDemo").orNull.toBoolean().toString())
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
    implementation("androidx.compose.animation:animation-core")   // animaciones del fondo del login
    implementation("androidx.compose.material:material-icons-core")   // iconos de la barra inferior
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
    // QR de asistencia: zxing dibuja el QR del docente; el escáner de Google Play services lo lee
    // (no pide permiso de cámara ni agrega CameraX).
    implementation(libs.zxing.core)
    implementation(libs.play.services.code.scanner)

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