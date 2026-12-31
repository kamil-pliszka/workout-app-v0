import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.androidKmpLibrary)
}

kotlin {
    android {
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }
        minSdk = 26
        namespace = "com.pl.myworkoutapp"
        experimentalProperties["android.experimental.kmp.enableAndroidResources"] = true
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }
    
    jvm()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            // Added uiTooling dependency to fix ClassNotFoundException: androidx.compose.ui.tooling.ComposeViewAdapter
            // This is required for Android Studio to render Composable previews in this module.
            implementation(libs.compose.uiTooling)
            implementation(libs.androidx.activity.compose)

            implementation(libs.koin.android)
            implementation(libs.koin.androidx.compose)
        }
        commonMain {
            dependencies {
                implementation(libs.compose.runtime)
                implementation(libs.compose.foundation)
                implementation(libs.compose.material3)
                implementation(libs.compose.ui)
                implementation(libs.compose.components.resources)
                implementation(libs.compose.uiToolingPreview)
                implementation(libs.androidx.lifecycle.viewmodelCompose)
                implementation(libs.androidx.lifecycle.runtimeCompose)

                implementation(libs.koin.compose)
                implementation(libs.koin.compose.viewmodel)
                api(libs.koin.core)

                implementation(projects.core)
                implementation(projects.domain)
                implementation(projects.data)
                implementation(projects.presentation)
                implementation(libs.androidx.room.runtime)
                implementation(libs.sqlite.bundled)
                implementation(libs.androidx.datastore)
                implementation(libs.androidx.datastore.preferences)
                implementation(libs.jetbrains.compose.navigation)
            }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutinesSwing)
            implementation(libs.webcam.capture)
            implementation(libs.slf4j.simple)
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.pl.myworkoutapp.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "com.pl.myworkoutapp"
            packageVersion = "1.0.0"

            windows {
                iconFile.set(file("../presentation/src/commonMain/composeResources/drawable/app_icon.png"))
            }
        }
    }
}


//tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
//    dependsOn(tasks.named("generateAppConfig"))
//}
//
//fun _runGitCommand(vararg args: String): String {
//    return try {
//        val process = ProcessBuilder("git", *args)
//            .redirectErrorStream(true)
//            .start()
//        process.inputStream.bufferedReader().use { it.readText().trim() }
//    } catch (e: Exception) {
//        ""
//    }
//}
//fun _gitCommitHash(): String =
//    _runGitCommand("rev-parse", "--short=8", "HEAD").ifBlank { "nogit" }
//
//fun _gitCommitEpoch(): String =
//    _runGitCommand("log", "-1", "--format=%ct").ifBlank { "0" }
//
//tasks.register("generateAppConfig") {
////    inputs.property("gitHash", _gitCommitHash())
////    inputs.property("gitEpoch", _gitCommitEpoch())
//
//    val outputDir = layout.buildDirectory.dir("generated/source/appConfig")
//
//    outputs.dir(outputDir)
//
//    doLast {
//        val hash = _gitCommitHash()
//        val epoch = _gitCommitEpoch()
//
//        val file = outputDir.get().file("AppConfig.kt").asFile
//        file.parentFile.mkdirs()
//        file.writeText("""
//            package com.pl.myworkoutapp
//
//            object AppConfig {
//                const val API_URL = "https://api.example.com"
//                const val IS_DEBUG = true
//                const val VERSION_HASH = "$hash"
//                const val VERSION_EPOCH = $epoch
//            }
//        """.trimIndent())
//    }
//}

abstract class GenerateAppConfigTask : DefaultTask() {

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Input
    abstract val gitHash: Property<String>

    @get:Input
    abstract val gitEpoch: Property<String>

    @TaskAction
    fun generate() {
        val hash = gitHash.get()
        val epoch = gitEpoch.get()

        val file = outputDir.get().file("AppConfig.kt").asFile
        file.parentFile.mkdirs()

        file.writeText("""
            package com.pl.myworkoutapp

            object AppConfig {
                const val API_URL = "https://api.example.com"
                const val VERSION_HASH = "$hash"
                const val VERSION_EPOCH = $epoch
            }
        """.trimIndent())
    }
}

abstract class GitCommandValueSource : ValueSource<String, GitCommandValueSource.Parameters> {

    interface Parameters : ValueSourceParameters {
        val workingDirectory: DirectoryProperty
        val arguments: ListProperty<String>
        val fallback: Property<String>
    }

    override fun obtain(): String {
        val fallbackValue = parameters.fallback.get()
        return try {
            val process = ProcessBuilder(listOf("git") + parameters.arguments.get())
                .directory(parameters.workingDirectory.get().asFile)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText().trim() }
            val exitCode = process.waitFor()
            if (exitCode == 0 && output.isNotEmpty()) output else fallbackValue
        } catch (_: Exception) {
            fallbackValue
        }
    }
}

val generateAppConfig = tasks.register<GenerateAppConfigTask>("generateAppConfig") {
    outputDir.set(layout.buildDirectory.dir("generated/source/appConfig"))
    //outputs.upToDateWhen { false }
    gitHash.set(
        providers.of(GitCommandValueSource::class) {
            parameters.workingDirectory.set(layout.projectDirectory)
            parameters.arguments.set(listOf("rev-parse", "--short=8", "HEAD"))
            parameters.fallback.set("nogit")
        }.map { value -> value.takeIf { it.matches(Regex("[0-9a-fA-F]+")) } ?: "nogit" }
    )
    gitEpoch.set(
        providers.of(GitCommandValueSource::class) {
            parameters.workingDirectory.set(layout.projectDirectory)
            parameters.arguments.set(listOf("log", "-1", "--format=%ct"))
            parameters.fallback.set("0")
        }.map { value -> value.toIntOrNull()?.toString() ?: "0" }
    )
}

kotlin.sourceSets.commonMain.configure {
    kotlin.srcDir(generateAppConfig.flatMap { it.outputDir })
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    dependsOn(generateAppConfig)
}
tasks.withType<com.google.devtools.ksp.gradle.KspAATask>().configureEach {
    dependsOn(generateAppConfig)
}