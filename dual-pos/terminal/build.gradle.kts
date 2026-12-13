plugins { id("com.android.application") }
android {
    namespace = "com.smartpos.terminal"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.smartpos.terminal"
        minSdk = 23
        targetSdk = 28
        versionCode = 4
        versionName = "2.2-demo"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
