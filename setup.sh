#!/usr/bin/env bash
# 小熊浏览器工程一键搭建脚本
set -e
cd "$(dirname "$0")"

mkdir -p \
  app/src/main/java/com/xiaoxiong/browser \
  app/src/main/java/com/xiaoxiong/browser/runtime \
  app/src/main/res/values \
  app/src/main/res/xml \
  core/dsl/src/main/java/com/xiaoxiong/browser/dsl \
  core/selector/src/main/java/com/xiaoxiong/browser/selector \
  core/recording/src/main/java/com/xiaoxiong/browser/recording \
  core/runtime/src/main/java/com/xiaoxiong/browser/runtime \
  core/storage/src/main/java/com/xiaoxiong/browser/storage \
  core/webview/src/main/java/com/xiaoxiong/browser/webview

# ============ settings.gradle.kts ============
cat > settings.gradle.kts << 'EOF'
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "XiaoxiongBrowser"
include(":app")
include(":core:dsl")
include(":core:selector")
include(":core:recording")
include(":core:runtime")
include(":core:storage")
include(":core:webview")
EOF

# ============ build.gradle.kts (root) ============
cat > build.gradle.kts << 'EOF'
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}
EOF

# ============ gradle/libs.versions.toml ============
cat > gradle/libs.versions.toml << 'EOF'
[versions]
kotlin = "2.0.21"
agp = "8.7.3"
compose-bom = "2024.10.01"
kotlinx-serialization = "1.7.3"
okhttp = "4.12.0"
jsoup = "1.17.2"
coroutines = "1.9.0"
room = "2.6.1"
ksp = "2.0.21-1.0.25"
junit = "4.13.2"

[libraries]
androidx-core = { group = "androidx.core", name = "core-ktx", version = "1.15.0" }
androidx-appcompat = { group = "androidx.appcompat", name = "appcompat", version = "1.7.0" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version = "1.9.3" }
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "compose-bom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "kotlinx-serialization" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
jsoup = { group = "org.jsoup", name = "jsoup", version.ref = "jsoup" }
room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
junit = { group = "junit", name = "junit", version.ref = "junit" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
EOF

# ============ gradle.properties ============
cat > gradle.properties << 'EOF'
org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
android.useAndroidX=true
kotlin.code.style=official
systemProp.http.proxyHost=127.0.0.1
systemProp.http.proxyPort=18080
systemProp.https.proxyHost=127.0.0.1
systemProp.https.proxyPort=18080
systemProp.java.net.preferIPv4Stack=true
EOF

# ============ app/build.gradle.kts ============
cat > app/build.gradle.kts << 'EOF'
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "com.xiaoxiong.browser"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.xiaoxiong.browser"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
        vectorDrawables { useSupportLibrary = true }
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    testOptions { unitTests.isReturnDefaultValues = true }
}
dependencies {
    implementation(project(":core:dsl"))
    implementation(project(":core:selector"))
    implementation(project(":core:recording"))
    implementation(project(":core:runtime"))
    implementation(project(":core:storage"))
    implementation(project(":core:webview"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
EOF

# ============ app/proguard-rules.pro ============
cat > app/proguard-rules.pro << 'EOF'
-keepattributes *Annotation*, Signature
-dontwarn org.jsoup.**
-dontwarn okhttp3.**
-keep class com.xiaoxiong.browser.dsl.** { *; }
EOF

# ============ app/AndroidManifest.xml ============
cat > app/src/main/AndroidManifest.xml << 'EOF'
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />
    <application
        android:allowBackup="true"
        android:label="小熊浏览器"
        android:supportsRtl="true"
        android:theme="@style/Theme.XiaoxiongBrowser"
        android:usesCleartextTraffic="true"
        android:icon="@android:drawable/sym_def_app_icon">
        <activity android:name=".MainActivity" android:exported="true"
            android:configChanges="orientation|screenSize|keyboardHidden"
            android:theme="@style/Theme.XiaoxiongBrowser">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <service android:name=".runtime.ScriptExecutionService" android:exported="false"
            android:foregroundServiceType="dataSync|specialUse">
            <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                android:value="文字游戏脚本后台执行" />
        </service>
    </application>
</manifest>
EOF

# ============ app/themes.xml ============
cat > app/src/main/res/values/themes.xml << 'EOF'
<resources xmlns:tools="http://schemas.android.com/tools">
    <style name="Theme.XiaoxiongBrowser" parent="android:Theme.Material.Light.NoActionBar">
        <item name="android:statusBarColor">@android:color/transparent</item>
    </style>
</resources>
EOF

# ============ 各 core 模块 gradle + manifest ============
for mod in core/dsl core/selector core/recording core/runtime core/storage core/webview; do
  name=$(basename $mod)
  cat > "$mod/build.gradle.kts" << GEOF
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
$(echo "$mod" | grep -q "storage" && echo "    alias(libs.plugins.ksp)" || echo "    alias(libs.plugins.kotlin.serialization)")
}
android {
    namespace = "com.xiaoxiong.browser.$name"
    compileSdk = 35
    defaultConfig { minSdk = 26 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
$(echo "$mod" | grep -q "dsl" && echo "    implementation(libs.kotlinx.serialization.json)\n    implementation(libs.kotlinx.coroutines.android)" || true)
$(echo "$mod" | grep -q "selector" && echo "    implementation(project(\":core:dsl\"))\n    implementation(libs.kotlinx.serialization.json)" || true)
$(echo "$mod" | grep -q "recording" && echo "    implementation(project(\":core:selector\"))\n    implementation(project(\":core:dsl\"))\n    implementation(libs.kotlinx.serialization.json)" || true)
$(echo "$mod" | grep -q "runtime" && echo "    implementation(project(\":core:dsl\"))\n    implementation(project(\":core:selector\"))\n    implementation(libs.okhttp)\n    implementation(libs.jsoup)\n    implementation(libs.kotlinx.serialization.json)\n    implementation(libs.kotlinx.coroutines.android)" || true)
$(echo "$mod" | grep -q "storage" && echo "    implementation(project(\":core:dsl\"))\n    implementation(libs.kotlinx.serialization.json)\n    implementation(libs.kotlinx.coroutines.android)\n    implementation(libs.room.runtime)\n    implementation(libs.room.ktx)\n    ksp(libs.room.compiler)" || true)
$(echo "$mod" | grep -q "webview" && echo "    implementation(project(\":core:dsl\"))\n    implementation(project(\":core:selector\"))\n    implementation(project(\":core:runtime\"))\n    implementation(project(\":core:recording\"))\n    implementation(libs.androidx.core)\n    implementation(libs.kotlinx.coroutines.android)" || true)
    testImplementation(libs.junit)
}
GEOF

  cat > "$mod/src/main/AndroidManifest.xml" << MEOF
<?xml version="1.0" encoding="utf-8"?>
<manifest package="com.xiaoxiong.browser.$name" xmlns:android="http://schemas.android.com/apk/res/android" />
MEOF
done

echo "=== GRADLE FILES DONE ==="
