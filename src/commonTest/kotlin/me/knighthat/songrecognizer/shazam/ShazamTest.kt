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

package me.knighthat.songrecognizer.shazam

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.util.PlatformUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.assertEquals
import kotlin.test.assertContains
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.math.PI
import kotlin.math.sin

class ShazamTest {

    private val US = ShazamLocale("en", "US", "America/Chicago")
    private val UK = ShazamLocale("en", "GB", "Europe/London")

    /** 12 s of noise, the same every time. */
    private fun noise(seconds: Int = 12): ShortArray {
        var seed = 12345
        return ShortArray(SIGNATURE_RATE * seconds) {
            seed = seed * 1664525 + 1013904223
            (seed ushr 16).toShort()
        }
    }

    /** 2 s of a 1 Hz wave, slow enough for linear interpolation to land on its samples. */
    private fun tone(rate: Int): ShortArray = ShortArray(rate * 2) { i ->
        (sin(2 * PI * i / rate) * 12000).toInt().toShort()
    }

    // Same noise and expected values as Metrolist's test of the generator this one is ported from
    @Test
    fun signatureMatchesTheReference() {
        val signature = Signature.of(noise())
        assertEquals(13241, signature.uri.length)
        assertEquals(-771824122, signature.uri.hashCode())
    }

    @Test
    fun signatureHasShazamsHeader() {
        val uri = Signature.of(noise()).uri
        assertTrue(uri.startsWith("data:audio/vnd.shazam.sig;base64,gCX+y"))
    }

    @Test
    fun silenceHasNoPeaks() {
        assertEquals(0, Signature.of(ShortArray(SIGNATURE_RATE * 10)).peaks)
    }

    @Test
    fun resampleKeepsLengthAndPitch() {
        val resampled = resample(tone(44_100), 44_100)
        assertEquals(SIGNATURE_RATE * 2, resampled.size)
        val expected = tone(SIGNATURE_RATE)
        val off = expected.indices.maxOf { kotlin.math.abs(expected[it] - resampled[it]) }
        assertTrue(off <= 2, "off by $off")
    }

    @Test
    fun silenceIsNotSent() = runTest {
        var requests = 0
        val shazam = shazam { requests++; respond("", HttpStatusCode.OK) }
        assertNull(shazam.recognize(ShortArray(SIGNATURE_RATE * 10), SIGNATURE_RATE, US))
        assertEquals(0, requests)
    }

    @Test
    fun notFoundIsNoMatch() = runTest {
        val shazam = shazam { respond("", HttpStatusCode.NotFound) }
        assertNull(shazam.recognize(noise(), SIGNATURE_RATE, US))
    }

    @Test
    fun tooManyRequestsThrows() = runTest {
        val shazam = shazam { respond("", HttpStatusCode.TooManyRequests) }
        assertFailsWith<ShazamException> { shazam.recognize(noise(), SIGNATURE_RATE, US) }
    }

    @Test
    fun theCallerNamesTheUserAgent() = runTest {
        var agent: String? = null
        val shazam = Shazam(
            HttpClient(MockEngine { request ->
                agent = request.headers[HttpHeaders.UserAgent]
                respond("", HttpStatusCode.NotFound)
            }),
            userAgent = "Player/1.0",
        )
        shazam.recognize(noise(), SIGNATURE_RATE, US)

        // A browser names itself
        assertEquals(if (PlatformUtils.IS_BROWSER) null else "Player/1.0", agent)
    }

    @Test
    fun requestCarriesTheSignature() = runTest {
        var path = ""
        var body = ""
        val shazam = shazam { request ->
            path = request.url.encodedPath
            body = request.body.toByteArray().decodeToString()
            respond("""{"matches":[]}""", HttpStatusCode.OK, JSON_HEADERS)
        }
        assertNull(shazam.recognize(noise(), SIGNATURE_RATE, UK))

        assertTrue(path.startsWith("/discovery/v5/en/GB/android/-/tag/"), path)
        val signature = Json.parseToJsonElement(body).jsonObject["signature"]!!.jsonObject
        assertTrue(signature["uri"]!!.jsonPrimitive.content.startsWith("data:audio/vnd.shazam.sig"))
        assertEquals("12000", signature["samplems"]!!.jsonPrimitive.content)
    }

    @Test
    fun matchIsRead() = runTest {
        val shazam = shazam { respond(MATCH, HttpStatusCode.OK, JSON_HEADERS) }
        val track = shazam.recognize(noise(), SIGNATURE_RATE, US)
        assertEquals(
            ShazamTrack(
                title = "Midnight Drive",
                artist = "Neon Coast",
                album = "Afterglow",
                cover = "https://example.com/hq.jpg",
                isrc = "XX0000000001",
                explicit = true,
                shazamUrl = "https://www.shazam.com/track/1/midnight-drive",
                youTubeMusicSearch = "https://music.youtube.com/search?q=Midnight+Drive+Neon+Coast&feature=shazam",
            ),
            track
        )
    }

    @Test
    fun soundPastTwelveSecondsIsLeftOut() {
        assertEquals(Signature.of(noise()).uri, Signature.of(noise(30)).uri)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun secondLookupWaitsForTheGap() = runTest {
        val shazam = shazam { respond("", HttpStatusCode.NotFound) }
        shazam.recognize(noise(), SIGNATURE_RATE, US)
        assertEquals(0, testScheduler.currentTime)

        shazam.recognize(noise(), SIGNATURE_RATE, US)
        // 3 s minus the sliver of real time that passed in between
        assertTrue(testScheduler.currentTime in 2_000..3_000, "waited ${testScheduler.currentTime} ms")
    }

    @Test
    fun serverErrorThrows() = runTest {
        val shazam = shazam { respond("", HttpStatusCode.InternalServerError) }
        val e = assertFailsWith<ShazamException> { shazam.recognize(noise(), SIGNATURE_RATE, US) }
        assertContains(e.message.orEmpty(), "500")
    }

    @Test
    fun unreachableServerThrowsWithTheCause() = runTest {
        val boom = IllegalStateException("no network")
        val shazam = shazam { throw boom }
        val e = assertFailsWith<ShazamException> { shazam.recognize(noise(), SIGNATURE_RATE, US) }
        // By type and message: coroutines may hand over a copy, to recover the stack trace
        val cause = assertIs<IllegalStateException>(e.cause)
        assertEquals("no network", cause.message)
    }

    @Test
    fun cancellationIsNotWrapped() = runTest {
        val shazam = shazam { throw CancellationException("stop") }
        assertFailsWith<CancellationException> { shazam.recognize(noise(), SIGNATURE_RATE, US) }
    }

    @Test
    fun unreadableAnswerThrows() = runTest {
        for (answer in listOf("not json", "[]")) {
            val shazam = shazam { respond(answer, HttpStatusCode.OK, JSON_HEADERS) }
            val e = assertFailsWith<ShazamException>(answer) {
                shazam.recognize(noise(), SIGNATURE_RATE, US)
            }
            assertNotNull(e.cause)
        }
    }

    @Test
    fun emptyLocaleAsksForEnglishAndTheUs() = runTest {
        var path = ""
        var language: String? = null
        val shazam = shazam { request ->
            path = request.url.encodedPath
            language = request.headers[HttpHeaders.ContentLanguage]
            respond("", HttpStatusCode.NotFound)
        }
        shazam.recognize(noise(), SIGNATURE_RATE, ShazamLocale("", "", "UTC"))

        assertTrue(path.startsWith("/discovery/v5/en/US/android/-/tag/"), path)
        assertEquals("en_US", language)
    }

    @Test
    fun answerWithoutTrackIsNoMatch() {
        assertNull(Shazam.parse(Json.parseToJsonElement("""{"matches":[]}""").jsonObject))
        assertNull(Shazam.parse(Json.parseToJsonElement("""{"track":null}""").jsonObject))
    }

    @Test
    fun trackWithoutTitleIsNoMatch() {
        assertNull(Shazam.parse(parseObject("""{"track":{"subtitle":"Neon Coast"}}""")))
        assertNull(Shazam.parse(parseObject("""{"track":{"title":"  "}}""")))
    }

    @Test
    fun bareTrackKeepsOnlyTheTitle() {
        assertEquals(
            ShazamTrack("Midnight Drive", "", null, null, null, false, null, null),
            Shazam.parse(parseObject("""{"track":{"title":"Midnight Drive"}}"""))
        )
    }

    @Test
    fun missingPartsFallBack() {
        val track = Shazam.parse(
            parseObject(
                """
                {"track": {
                  "title": "T", "subtitle": "A", "url": "https://www.shazam.com/track/1",
                  "images": {"coverart": "https://example.com/c.jpg"},
                  "hub": {"providers": [{"type": "SPOTIFY", "actions": [{"uri": "spotify:x"}]}]},
                  "sections": [{"type": "LYRICS"}]
                }}
                """
            )
        )
        assertEquals("https://example.com/c.jpg", track?.cover)
        assertEquals("https://www.shazam.com/track/1", track?.shazamUrl)
        assertNull(track?.album)
        assertNull(track?.youTubeMusicSearch)
        assertEquals(false, track?.explicit)
    }

    private fun parseObject(text: String) = Json.parseToJsonElement(text).jsonObject

    private fun shazam(
        handler: suspend io.ktor.client.engine.mock.MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> io.ktor.client.request.HttpResponseData
    ) = Shazam(HttpClient(MockEngine(handler)))

    private companion object {
        val JSON_HEADERS = headersOf("Content-Type", "application/json")

        val MATCH = """
            {
              "matches": [{"id": "1"}],
              "track": {
                "key": "1",
                "title": "Midnight Drive",
                "subtitle": "Neon Coast",
                "isrc": "XX0000000001",
                "url": "https://www.shazam.com/track/1",
                "share": {"href": "https://www.shazam.com/track/1/midnight-drive"},
                "hub": {
                  "explicit": true,
                  "providers": [
                    {"type": "SPOTIFY", "actions": [{"uri": "spotify:search:Midnight%20Drive"}]},
                    {"type": "YOUTUBEMUSIC", "actions": [{"uri": "https://music.youtube.com/search?q=Midnight+Drive+Neon+Coast&feature=shazam"}]}
                  ]
                },
                "images": {"coverart": "https://example.com/c.jpg", "coverarthq": "https://example.com/hq.jpg"},
                "sections": [
                  {"type": "SONG", "metadata": [
                    {"title": "Album", "text": "Afterglow"},
                    {"title": "Released", "text": "2020"}
                  ]},
                  {"type": "LYRICS"}
                ]
              }
            }
        """.trimIndent()
    }
}
