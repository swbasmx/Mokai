plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
}

android {
    namespace = "mx.mokai"
    compileSdk = 35
    defaultConfig {
        applicationId = "mx.mokai"
        minSdk = 26
        targetSdk = 35
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "1.3.0"
        val abi = providers.gradleProperty("abi").getOrElse("armeabi-v7a")
        require(abi in setOf("armeabi-v7a", "arm64-v8a"))
        buildConfigField("String", "TARGET_ABI", "\"$abi\"")
        ndk { abiFilters += abi }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    System.getenv("SIGNING_PASSWORD")?.let { password ->
        val signing = signingConfigs.create("mokai") {
            storeFile = file("${System.getenv("RUNNER_TEMP")}/mokai.p12")
            storePassword = password
            keyAlias = "mokai"
            keyPassword = password
        }
        buildTypes.getByName("release") { signingConfig = signing }
    }
}

dependencies {
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.palette:palette-ktx:1.0.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
