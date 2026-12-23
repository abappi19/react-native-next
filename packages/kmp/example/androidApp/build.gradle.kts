plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// The web app's export, bundled as assets/inlaid-www. x.inlaid.html replaces x.html (spec/WEB-BUILD.md).
val webOut = file("../../../../examples/next/out") // the shared example web app
val inlaidWww by tasks.registering(Sync::class) {
    from(webOut) {
        exclude { it.name.endsWith(".html") && File(it.file.parentFile, it.name.replace(Regex("\\.html$"), ".inlaid.html")).exists() }
        rename("(.*)\\.inlaid\\.html", "$1.html")
    }
    into(layout.buildDirectory.dir("inlaid/inlaid-www"))
}
tasks.named("preBuild") { dependsOn(inlaidWww) }

android {
    namespace = "dev.axonpack.inlaid.example"
    // Compose 1.13 needs API 37.1.
    compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "dev.axonpack.inlaid.example"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    sourceSets.getByName("main").assets.directories += "build/inlaid"
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
}
