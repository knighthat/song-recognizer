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

@file:OptIn(ExperimentalForeignApi::class)

package me.knighthat.songrecognizer.example

import io.ktor.client.HttpClient
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.runBlocking
import me.knighthat.songrecognizer.shazam.Shazam
import me.knighthat.songrecognizer.shazam.ShazamLocale
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import platform.posix.getenv

private const val SAMPLE_RATE = 16_000

/**
 * Linux, Windows and macOS programs without a JVM:
 * `./gradlew :native:runDebugExecutableLinuxX64` (or `MingwX64`, `MacosArm64`), with
 * SONG_RECOGNIZER_PCM set to the path of a raw clip, see the README.
 */
fun main() = runBlocking {
    val path = getenv("SONG_RECOGNIZER_PCM")?.toKString()
    if (path == null) {
        println("Set SONG_RECOGNIZER_PCM to a raw 16 kHz, mono, 16-bit clip.")
        return@runBlocking
    }
    val pcm = read(path)
    if (pcm == null) {
        println("Couldn't open $path")
        return@runBlocking
    }

    // The engine is the one in this target's dependencies
    val client = HttpClient()
    try {
        println(Shazam(client).recognize(pcm, SAMPLE_RATE, ShazamLocale("en", "US", "UTC")) ?: "No match")
    } finally {
        client.close()
    }
}

/** At most the first 12 seconds of the file at [path]. */
private fun read(path: String): ShortArray? {
    val file = fopen(path, "rb") ?: return null
    val bytes = ByteArray(SAMPLE_RATE * 12 * 2)
    val read = try {
        bytes.usePinned { fread(it.addressOf(0), 1.convert(), bytes.size.convert(), file).toLong() }
    } finally {
        fclose(file)
    }
    return ShortArray((read / 2).toInt()) {
        ((bytes[it * 2].toInt() and 0xFF) or (bytes[it * 2 + 1].toInt() shl 8)).toShort()
    }
}
