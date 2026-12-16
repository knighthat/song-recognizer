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

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.songrecognizer.shazam.Shazam
import me.knighthat.songrecognizer.shazam.ShazamLocale
import java.util.Locale
import java.util.TimeZone

private const val SAMPLE_RATE = 44_100
private const val SECONDS = 12

/** Listens to the microphone for 12 seconds and names the song it heard. */
class MainActivity : Activity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client = HttpClient(OkHttp)
    private val shazam = Shazam(client)

    private lateinit var status: TextView
    private lateinit var button: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        status = TextView(this).apply { text = "Ready" }
        button = Button(this).apply {
            text = "Recognize"
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    recognize()
                else
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 0)
            }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(button)
            addView(status)
        })
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) recognize()
        else status.text = "The microphone isn't allowed"
    }

    override fun onDestroy() {
        scope.cancel()
        client.close()
        super.onDestroy()
    }

    private fun recognize() {
        button.isEnabled = false
        scope.launch {
            try {
                status.text = "Listening for $SECONDS seconds"
                val pcm = withContext(Dispatchers.IO) { record() }
                status.text = "Recognizing"
                val locale = Locale.getDefault()
                val track = shazam.recognize(
                    pcm, SAMPLE_RATE,
                    ShazamLocale(locale.language, locale.country, TimeZone.getDefault().id),
                )
                status.text = track?.let { "${it.title}\n${it.artist}" } ?: "No match"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status.text = "Failed: ${e.message}"
            } finally {
                button.isEnabled = true
            }
        }
    }

    // Only called once the permission is granted
    @SuppressLint("MissingPermission")
    private fun CoroutineScope.record(): ShortArray {
        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC, SAMPLE_RATE, channel, encoding,
            AudioRecord.getMinBufferSize(SAMPLE_RATE, channel, encoding) * 4,
        )
        val samples = ShortArray(SAMPLE_RATE * SECONDS)
        try {
            recorder.startRecording()
            var read = 0
            while (read < samples.size) {
                ensureActive()
                val count = recorder.read(samples, read, minOf(4096, samples.size - read))
                check(count >= 0) { "Recording failed ($count)" }
                read += count
            }
        } finally {
            recorder.release()
        }
        return samples
    }
}
