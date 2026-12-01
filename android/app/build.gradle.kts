import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// SUPABASE_URL / SUPABASE_ANON_KEY / GOOGLE_WEB_CLIENT_ID come from android/local.properties (git-ignored).
// Missing values are fine: the app launches into a "Backend not configured" state.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun localProp(name: String): String =
    (localProps.getProperty(name) ?: providers.environmentVariable(name).orNull ?: "").trim()

fun String.asBuildConfigString(): String = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "app.sparebirds"
    // Android 17 QPR (37.2): required by Compose 1.13 / the 2026.11 BOM.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.sparebirds"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "SUPABASE_URL", localProp("SUPABASE_URL").asBuildConfigString())
        buildConfigField("String", "SUPABASE_ANON_KEY", localProp("SUPABASE_ANON_KEY").asBuildConfigString())
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", localProp("GOOGLE_WEB_CLIENT_ID").asBuildConfigString())
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = true
        warningsAsErrors = false
        checkDependencies = false
        // New library versions appear constantly; that is not a build failure.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/INDEX.LIST", "/META-INF/io.netty.versions.properties")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}

// ---------------------------------------------------------------- design tokens
// design/tokens.json -> `node design/build-tokens.mjs` -> design/dist/SpareBirdsTokens.kt.
// `./gradlew :app:syncDesignTokens` copies the generated file into this module;
// every build checks the copy is current, so it can't drift silently.
val tokensSource = rootProject.layout.projectDirectory.file("../design/dist/SpareBirdsTokens.kt")
val tokensTargetDir = layout.projectDirectory.dir("src/main/java/app/sparebirds/design")

tasks.register<Copy>("syncDesignTokens") {
    group = "sparebirds"
    description = "Copy design/dist/SpareBirdsTokens.kt into the app module (run node design/build-tokens.mjs first)."
    from(tokensSource)
    into(tokensTargetDir)
}

val checkDesignTokens = tasks.register("checkDesignTokens") {
    group = "verification"
    description = "Fail if the app's SpareBirdsTokens.kt differs from design/dist."
    val src = tokensSource.asFile
    val dst = tokensTargetDir.file("SpareBirdsTokens.kt").asFile
    inputs.files(src, dst).optional()
    doLast {
        if (src.exists() && (!dst.exists() || src.readText() != dst.readText())) {
            throw GradleException("SpareBirdsTokens.kt is out of date. Run: node design/build-tokens.mjs && ./gradlew :app:syncDesignTokens")
        }
    }
}
tasks.named("preBuild") { dependsOn(checkDesignTokens) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.security.crypto)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.storage)
    implementation(libs.supabase.realtime)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.settings)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)
    implementation(libs.googleid)
    implementation(libs.play.services.location)

    testImplementation(libs.junit)
}
