plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.SmartDry"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.SmartDry"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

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
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

}

dependencies {

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    implementation("androidx.viewpager2:viewpager2:1.1.0")


    implementation("com.google.firebase:firebase-auth")

    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation(platform("com.google.firebase:firebase-bom:34.19.0"))
    implementation("com.firebaseui:firebase-ui-auth:9.1.1")
    implementation("com.facebook.android:facebook-login:18.0.3")
//    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("com.android.volley:volley:1.2.1")

// Firestore
    implementation("com.google.firebase:firebase-firestore")

// RecyclerView
    implementation("androidx.recyclerview:recyclerview:1.4.0")

// 老师 U2 教案的 FirestoreRecyclerAdapter
    implementation("com.firebaseui:firebase-ui-firestore:9.1.1")

// 老师 Firebase 头像练习使用的图片加载库
    implementation("com.android.volley:volley:1.2.1")
    implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")


}