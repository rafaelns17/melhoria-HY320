plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "br.hy320.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "br.hy320.launcher"
        // shortcut: só Android 11 (o HY320); se um dia usar outro aparelho, baixar o minSdk e checar as APIs 30+.
        minSdk = 30
        targetSdk = 30
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // Única dependência: a lista com rolagem por D-Pad (RecyclerView) é a que melhor funciona sem mouse.
    implementation("androidx.recyclerview:recyclerview:1.3.2")
}
