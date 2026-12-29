plugins { id("com.android.application"); kotlin("android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
    namespace = "kr.documentstudio"
    compileSdk = 36
    defaultConfig {
        applicationId = "kr.documentstudio.releasepreview"
        minSdk = 29
        targetSdk = 36
        val phoneAbi = providers.gradleProperty("studioAbi").orNull
        require(phoneAbi == null || phoneAbi in listOf("arm64-v8a", "x86_64")) { "Unsupported studioAbi" }
        ndk { abiFilters += phoneAbi?.let { listOf(it) } ?: listOf("arm64-v8a", "x86_64") }
        versionCode = 26
        versionName = "0.8.16-preview"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    sourceSets.getByName("main").assets.srcDir(rootProject.file(".engine-cache/hangul/runtime"))
    sourceSets.getByName("main").assets.srcDir(rootProject.file(".engine-cache/studio-fonts/assets"))
    sourceSets.getByName("androidTest").assets.srcDir(rootProject.file("artifacts/open-fixtures/android-assets"))
    testOptions {unitTests.isIncludeAndroidResources=true}
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildTypes { release { isMinifyEnabled = false } }
    signingConfigs.getByName("debug") {
        enableV1Signing = true
        enableV2Signing = true
        enableV3Signing = true
    }
    val keystore = System.getenv("STUDIO_KEYSTORE")
    if (!keystore.isNullOrBlank()) {
        val releaseSigning = signingConfigs.create("studioRelease") {
            storeFile = file(keystore)
            storePassword = requireNotNull(System.getenv("STUDIO_STORE_PASSWORD"))
            keyAlias = requireNotNull(System.getenv("STUDIO_KEY_ALIAS"))
            keyPassword = requireNotNull(System.getenv("STUDIO_KEY_PASSWORD"))
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        buildTypes.getByName("release").signingConfig = releaseSigning
        buildTypes.getByName("debug").signingConfig = releaseSigning
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += "**/*.so"
        }
        dex {
            useLegacyPackaging = true
        }
        resources.excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE", "META-INF/LICENSE.txt", "META-INF/NOTICE", "META-INF/NOTICE.txt", "META-INF/versions/**", "META-INF/services/javax.xml.stream.*")
    }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    androidTestImplementation(files(rootProject.project(":core").layout.buildDirectory.file("libs/hwplib-1.1.11-studio.jar")).builtBy(":core:prepareHwplibRuntime"))
    implementation(project(":officeruntime"))
    implementation(project(":core"))
    implementation(platform("androidx.compose:compose-bom:2025.09.01"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0") {
        exclude(group = "org.bouncycastle")
        exclude(group = "commons-io")
    }
    implementation("commons-io:commons-io:2.20.0")
    implementation("org.commonmark:commonmark:0.25.0")
    implementation("org.commonmark:commonmark-ext-gfm-tables:0.25.0")
    implementation("org.commonmark:commonmark-ext-gfm-strikethrough:0.25.0")
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.09.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

val prepareHangulEngine by tasks.registering(Exec::class) {
    commandLine("python3",rootProject.file("scripts/prepare-hangul-engine.py").absolutePath)
    inputs.dir(rootProject.file("web/hangul"))
    inputs.dir(rootProject.file("shared/editor-ui"))
    inputs.file(rootProject.file("scripts/prepare-hangul-engine.py"))
    outputs.dir(rootProject.file(".engine-cache/hangul/runtime"))
}
tasks.named("preBuild") {dependsOn(prepareHangulEngine)}

tasks.named("preBuild") {dependsOn(rootProject.tasks.named("prepareStudioFonts"))}

tasks.register("writeQualityRuntimeInventory") {
    doLast {
        val modules=configurations.getByName("releaseRuntimeClasspath").incoming.resolutionResult.allComponents
            .mapNotNull {it.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier}
            .map {it.group+":"+it.module+":"+it.version}.distinct().sorted()
        val target=layout.buildDirectory.file("quality/release-runtime-maven.txt").get().asFile
        target.parentFile.mkdirs();target.writeText(modules.joinToString("\n")+"\n")
        println("QUALITY_RUNTIME_MODULES "+modules.size)
    }
}
