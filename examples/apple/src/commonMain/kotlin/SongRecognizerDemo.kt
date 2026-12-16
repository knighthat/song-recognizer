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
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.cinterop.reinterpret
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import me.knighthat.songrecognizer.shazam.Shazam
import me.knighthat.songrecognizer.shazam.ShazamLocale
import platform.Foundation.NSData

/**
 * What Swift sees of the library. `suspend` functions and `ShortArray`s are awkward from Swift, so
 * this takes `Data` and answers in a callback. It is shared by iOS, macOS, tvOS and watchOS apps.
 */
class SongRecognizerDemo {

    private val scope = MainScope()
    private val shazam = Shazam(HttpClient())

    /** [clip] is raw 16 kHz, mono, 16-bit little-endian samples. */
    fun recognize(clip: NSData, onResult: (String) -> Unit) {
        val bytes = clip.bytes?.reinterpret<ByteVar>() ?: return onResult("The clip is empty")
        val pcm = ShortArray((clip.length / 2u).toInt()) {
            ((bytes[it * 2].toInt() and 0xFF) or (bytes[it * 2 + 1].toInt() shl 8)).toShort()
        }
        scope.launch {
            onResult(
                try {
                    shazam.recognize(pcm, 16_000, ShazamLocale("en", "US", "UTC"))?.toString() ?: "No match"
                } catch (e: Exception) {
                    "Failed: ${e.message}"
                }
            )
        }
    }
}
