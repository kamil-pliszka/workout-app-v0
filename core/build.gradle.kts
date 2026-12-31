plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
}

abstract class GenerateAppBuildInfoTask : DefaultTask() {

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Input
    abstract val gitHash: Property<String>

    @get:Input
    abstract val gitEpoch: Property<String>

    @TaskAction
    fun generate() {
        val file = outputDir.get().file("AppBuildInfo.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package com.pl.myworkoutapp.core

            object AppBuildInfo {
                const val VERSION_HASH = "${gitHash.get()}"
                const val VERSION_EPOCH = "${gitEpoch.get()}"
            }
            """.trimIndent()
        )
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

val generateAppBuildInfo = tasks.register<GenerateAppBuildInfoTask>("generateAppBuildInfo") {
    outputDir.set(layout.buildDirectory.dir("generated/source/appBuildInfo"))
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
        }.map { value -> value.toLongOrNull()?.toString() ?: "0" }
    )
}

kotlin {
    android {
        compileSdk {
            version = release(37) {
                minorApiLevel = 2
            }
        }
        minSdk = 26
        namespace = "com.pl.myworkoutapp.core"
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    )
    jvm()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

kotlin.sourceSets.commonMain.configure {
    kotlin.srcDir(generateAppBuildInfo.flatMap { it.outputDir })
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    dependsOn(generateAppBuildInfo)
}
