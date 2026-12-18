/*
 * song-recognizer
 * Copyright (C) 2026 KnightHat
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    // Publishes every target this machine can build, to Maven Central
    alias(libs.plugins.maven.publish)
}

group = "me.knighthat"
// The release workflow gives the version, anything else is not a release.
version = System.getenv("VERSION") ?: "1.0.0-SNAPSHOT"

// The license goes with everything that is published, in the jars and in the POMs
tasks.withType<Jar>().configureEach {
    from(layout.projectDirectory.file("LICENSE")) { into("META-INF") }
}

mavenPublishing {
    coordinates("me.knighthat", "song-recognizer", version.toString())
    // Needs the account of the Central Portal in the environment, only a release has it
    publishToMavenCentral()
    // Needs the key in the environment, local builds go without
    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
    pom {
        name = "song-recognizer"
        description = "Names a song from a few seconds of recorded sound, from Kotlin Multiplatform"
        url = "https://github.com/knighthat/song-recognizer"
        licenses {
            license {
                name = "GNU General Public License, Version 3 or later"
                url = "https://www.gnu.org/licenses/gpl-3.0.txt"
            }
        }
        developers {
            developer {
                id = "knighthat"
                name = "KnightHat"
                url = "https://github.com/knighthat"
            }
        }
        scm {
            url = "https://github.com/knighthat/song-recognizer"
            connection = "scm:git:https://github.com/knighthat/song-recognizer.git"
        }
    }
}

kotlin {
    android {
        namespace = "me.knighthat.songrecognizer"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = libs.versions.minSdk.get().toInt()
        compilerOptions.jvmTarget = JvmTarget.JVM_17

        withHostTest {}
    }
    // Desktop, and anything else on a JVM
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_17
    }
    // Apple, only built on a Mac
    iosArm64()
    iosSimulatorArm64()
    iosX64()
    macosArm64()
    tvosArm64()
    tvosSimulatorArm64()
    watchosArm64()
    watchosDeviceArm64()
    watchosSimulatorArm64()
    // Linux and Windows without a JVM
    linuxX64()
    linuxArm64()
    mingwX64()
    js {
        browser()
        nodejs()
    }
    wasmJs {
        browser()
        nodejs()
    }

    sourceSets {
        commonMain.dependencies {
            // The caller hands its client over, with whatever engine it likes
            api(libs.ktor.client.core)
            api(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}
