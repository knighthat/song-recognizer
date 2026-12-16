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
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.runBlocking
import me.knighthat.songrecognizer.shazam.Shazam
import me.knighthat.songrecognizer.shazam.ShazamLocale
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.TimeZone
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem

private const val SECONDS = 12

/**
 * A desktop or server app. It listens to the microphone for 12 seconds, or reads an audio file
 * with ffmpeg when SONG_RECOGNIZER_FILE has the path of one:
 *
 *     SONG_RECOGNIZER_FILE=/path/to/song.opus ../gradlew :jvm:run
 */
fun main() = runBlocking {
    val file = System.getenv("SONG_RECOGNIZER_FILE")
    val sampleRate = if (file == null) 44_100 else 16_000
    val pcm = if (file == null) record(sampleRate) else decode(File(file), sampleRate)

    HttpClient(CIO).use { client ->
        val locale = ShazamLocale(
            language = Locale.getDefault().language,
            country = Locale.getDefault().country,
            timeZone = TimeZone.getDefault().id,
        )
        println(Shazam(client).recognize(pcm, sampleRate, locale) ?: "No match")
    }
}

private fun record(sampleRate: Int): ShortArray {
    val format = AudioFormat(sampleRate.toFloat(), 16, 1, true, false)
    val bytes = ByteArray(sampleRate * SECONDS * 2)
    AudioSystem.getTargetDataLine(format).use { line ->
        line.open(format)
        line.start()
        println("Listening for $SECONDS seconds")
        var read = 0
        while (read < bytes.size) read += line.read(bytes, read, bytes.size - read)
    }
    return bytes.toSamples()
}

private fun decode(file: File, sampleRate: Int): ShortArray {
    val process = ProcessBuilder(
        "ffmpeg", "-nostdin", "-v", "error", "-i", file.absolutePath,
        "-t", "$SECONDS", "-f", "s16le", "-ac", "1", "-ar", "$sampleRate", "-",
    ).redirectError(ProcessBuilder.Redirect.INHERIT).start()
    val bytes = process.inputStream.readBytes()
    check(process.waitFor() == 0) { "ffmpeg couldn't read $file" }
    return bytes.toSamples()
}

private fun ByteArray.toSamples(): ShortArray {
    val samples = ShortArray(size / 2)
    ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
    return samples
}
