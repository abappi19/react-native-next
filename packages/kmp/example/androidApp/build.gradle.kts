plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// The web app's export, bundled as assets/inlayer-www. x.inlayer.html replaces x.html (spec/WEB-BUILD.md).
val webOut = file("../../../../example/web/out") // the shared example web app
val inlayerWww by tasks.registering(Sync::class) {
    from(webOut) {
        exclude { it.name.endsWith(".html") && File(it.file.parentFile, it.name.replace(Regex("\\.html$"), ".inlayer.html")).exists() }
        rename("(.*)\\.inlayer\\.html", "$1.html")
    }
    into(layout.buildDirectory.dir("inlayer/inlayer-www"))
}
tasks.named("preBuild") { dependsOn(inlayerWww) }

android {
    namespace = "dev.axonpack.inlayer.example"
    // Compose 1.13 needs API 37.1.
    compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "dev.axonpack.inlayer.example"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
    }
    sourceSets.getByName("main").assets.directories += "build/inlayer"
    // AGP drops asset folders starting with "_" by default: _inlayer (the route table) and Next's _next.
    androidResources { ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~" }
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
