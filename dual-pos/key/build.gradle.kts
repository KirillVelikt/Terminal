plugins { id("com.android.application") }
android {
    namespace = "com.smartpos.key"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.smartpos.key"
        minSdk = 23
        targetSdk = 28
        versionCode = 4
        versionName = "2.2-demo"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
