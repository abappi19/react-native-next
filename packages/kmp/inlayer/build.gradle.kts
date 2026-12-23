plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.mavenPublish)
}

// The shared core in native/android: the resolver is plain Kotlin, so every target compiles it; the
// interceptor, the files source and the transport compile into the Android target only.
val nativeAndroid = rootDir.resolve("../../native/android/src/main/java/dev/axonpack/inlayer")
val nativeCommonSources by tasks.registering(Sync::class) {
    from(nativeAndroid) { include("RouteResolver.kt") }
    into(layout.buildDirectory.dir("native/common"))
}
val nativeAndroidSources by tasks.registering(Sync::class) {
    from(nativeAndroid) { exclude("RouteResolver.kt") }
    into(layout.buildDirectory.dir("native/android"))
}

// spec/fixtures as Kotlin string constants, so commonTest reads them the same way on every target.
val specFixtures by tasks.registering {
    val fixtures = rootDir.resolve("../../spec/fixtures")
    val out = layout.buildDirectory.dir("generated/spec")
    inputs.dir(fixtures)
    outputs.dir(out)
    doLast {
        val entries = fixtures.walk().filter { it.extension == "json" }.sorted().joinToString("\n") { file ->
            val text = file.readText().replace("$", "\${'$'}")
            "        \"${file.relativeTo(fixtures).invariantSeparatorsPath}\" to \"\"\"$text\"\"\","
        }
        val dir = out.get().asFile.resolve("dev/axonpack/inlayer").apply { mkdirs() }
        dir.resolve("SpecFixtures.kt").writeText(
            "package dev.axonpack.inlayer\n\ninternal val specFixtures = mapOf(\n$entries\n)\n",
        )
    }
}

kotlin {
    // No explicitApi(): the native/android sources compiled in here don't mark their visibility.
    compilerOptions { optIn.add("kotlinx.coroutines.ExperimentalCoroutinesApi") } // test virtual-time APIs
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation {}

    android {
        namespace = "dev.axonpack.inlayer"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
        withHostTest {}
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain { kotlin.srcDir(nativeCommonSources) }
        androidMain { kotlin.srcDir(nativeAndroidSources) }
        commonTest { kotlin.srcDir(specFixtures) }
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.json) // KSerializer is in the bridge's public API
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose) // BackHandler
            implementation(libs.androidx.webkit) // the transport's web message listener
        }
    }
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()

    pom {
        name = "Inlayer"
        description = "Runs a web app's static build inside a Kotlin Multiplatform app, with a typed bridge to native code."
        inceptionYear = "2026"
        url = "https://github.com/axonpack/inlayer/"
        licenses {
            license {
                name = "MIT License"
                url = "https://opensource.org/licenses/MIT"
                distribution = "https://opensource.org/licenses/MIT"
            }
        }
        developers {
            developer {
                id = "abappi19"
                name = "Muhammad Bappi"
                url = "https://github.com/abappi19"
            }
        }
        scm {
            url = "https://github.com/axonpack/inlayer/"
            connection = "scm:git:git://github.com/axonpack/inlayer.git"
            developerConnection = "scm:git:ssh://git@github.com/axonpack/inlayer.git"
        }
    }
}
