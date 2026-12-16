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

package me.knighthat.songrecognizer.example

import io.ktor.client.HttpClient
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import me.knighthat.songrecognizer.shazam.Shazam
import me.knighthat.songrecognizer.shazam.ShazamLocale

@JsModule("fs")
private external object Fs {
    fun readFileSync(path: String): dynamic
}

private external val process: dynamic

/**
 * SONG_RECOGNIZER_PCM=/path/to/clip.pcm `./gradlew :node:jsNodeProductionRun`, with a raw 16 kHz,
 * mono, 16-bit clip, see the README.
 */
fun main() {
    val path = process.env["SONG_RECOGNIZER_PCM"] as? String
    if (path == null) {
        println("Set SONG_RECOGNIZER_PCM to a raw 16 kHz, mono, 16-bit clip.")
        return
    }
    val bytes = Fs.readFileSync(path)
    val pcm = ShortArray((bytes.length as Int) / 2) { (bytes.readInt16LE(it * 2) as Int).toShort() }

    MainScope().launch {
        val client = HttpClient()
        try {
            println(Shazam(client).recognize(pcm, 16_000, ShazamLocale("en", "US", "UTC")) ?: "No match")
        } finally {
            client.close()
        }
    }
}
