plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}
android {
    namespace = "com.fieldix.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.fieldix.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.0.4"
    }
    signingConfigs {
        val ks = System.getenv("FIELDIX_KEYSTORE_FILE")
        val sp = System.getenv("FIELDIX_STORE_PASSWORD")
        val alias = System.getenv("FIELDIX_KEY_ALIAS")
        val kp = System.getenv("FIELDIX_KEY_PASSWORD")
        if (!ks.isNullOrBlank() && !sp.isNullOrBlank() && !alias.isNullOrBlank() && !kp.isNullOrBlank()) {
            create("release") {
                storeFile = file(ks)
                storePassword = sp
                keyAlias = alias
                keyPassword = kp
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("net.sourceforge.jexcelapi:jxl:2.6.12")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
