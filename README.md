# song-recognizer

Names a song from a few seconds of recorded sound. Kotlin Multiplatform, on
[Ktor](https://ktor.io): Android, JVM (desktop), iOS, macOS, tvOS, watchOS, Linux, Windows,
JavaScript and Wasm. For now the only source is Shazam.

## Use

You record, the library turns the sound into a signature and looks it up. Hand it your `HttpClient`:

```kotlin
val shazam = Shazam(httpClient)

val song = shazam.recognize(
    pcm = samples,          // mono, 16-bit
    sampleRate = 44_100,
    locale = ShazamLocale(language = "en", country = "US", timeZone = "America/Chicago"),
)
// ShazamTrack(title, artist, album, cover, isrc, ...), or null when nothing matched
```

About 12 seconds of sound are enough; more is ignored. It throws `ShazamException` when Shazam can't
be reached or answers with an error. Lookups are at least 3 seconds apart.

## Shazam

Shazam has no public API. This asks the undocumented server its own Android app uses, the way
[SongRec](https://github.com/marin-m/SongRec) and
[Metrolist](https://github.com/MetrolistGroup/Metrolist) do. It is against Shazam's terms and can
change or close without notice. Requests call themselves what Shazam's app does; pass `userAgent`
to `Shazam` for something else.

## In a browser

No `User-Agent` header is sent there, and Shazam's server has to allow requests from your page's
origin (CORS). Neither has been tried in a browser yet.

## License

[GPL-3.0-or-later](LICENSE). The signature code is adapted from SongRec and Metrolist, both GPL-3.0.
