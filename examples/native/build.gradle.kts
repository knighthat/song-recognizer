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

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

kotlin {
    linuxX64 { binaries.executable { entryPoint = "me.knighthat.songrecognizer.example.main" } }
    mingwX64 { binaries.executable { entryPoint = "me.knighthat.songrecognizer.example.main" } }
    macosArm64 { binaries.executable { entryPoint = "me.knighthat.songrecognizer.example.main" } }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.song.recognizer)
            implementation(libs.kotlinx.coroutines.core)
        }
        linuxMain.dependencies {
            implementation(libs.ktor.client.curl)
        }
        mingwMain.dependencies {
            implementation(libs.ktor.client.winhttp)
        }
        macosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}
