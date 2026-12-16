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

@file:OptIn(ExperimentalWasmJsInterop::class)

package me.knighthat.songrecognizer.example

import io.ktor.client.HttpClient
import kotlinx.browser.document
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import me.knighthat.songrecognizer.shazam.Shazam
import me.knighthat.songrecognizer.shazam.ShazamLocale
import org.w3c.dom.HTMLInputElement
import org.w3c.files.FileReader
import kotlin.io.encoding.Base64
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Runs in a browser, as JavaScript and as Wasm. Shazam's server has to allow requests from the
 * page's origin (CORS), which hasn't been tried.
 */
fun main() {
    val scope = MainScope()
    val shazam = Shazam(HttpClient())
    val status = document.getElementById("status")!!

    document.getElementById("recognize")!!.addEventListener("click", {
        val file = (document.getElementById("clip") as HTMLInputElement).files?.item(0)
        if (file == null) {
            status.textContent = "Choose a clip first"
        } else {
            val reader = FileReader()
            reader.onload = {
                val bytes = Base64.decode(reader.result.toString().substringAfter(","))
                val pcm = ShortArray(bytes.size / 2) {
                    ((bytes[it * 2].toInt() and 0xFF) or (bytes[it * 2 + 1].toInt() shl 8)).toShort()
                }
                status.textContent = "Recognizing"
                scope.launch {
                    status.textContent = try {
                        shazam.recognize(pcm, 16_000, ShazamLocale("en", "US", "UTC"))?.toString()
                            ?: "No match"
                    } catch (e: Exception) {
                        "Failed: ${e.message}"
                    }
                }
            }
            reader.readAsDataURL(file)
        }
    })
}
