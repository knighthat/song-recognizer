# song-recognizer

Names a song from a few seconds of recorded sound. Kotlin Multiplatform, on
[Ktor](https://ktor.io): Android, JVM (desktop), iOS, macOS, tvOS, watchOS, Linux, Windows,
JavaScript and Wasm. For now the only source is Shazam.

## Supported platforms

| Platform | Targets | HTTP engine to use |
|---|---|---|
| Android (minSdk 24) | `android` | OkHttp |
| JVM (desktop, server) | `jvm` | CIO |
| iOS | `iosArm64`, `iosSimulatorArm64`, `iosX64` | Darwin |
| macOS | `macosArm64` | Darwin |
| tvOS | `tvosArm64`, `tvosSimulatorArm64` | Darwin |
| watchOS | `watchosArm64`, `watchosDeviceArm64`, `watchosSimulatorArm64` | Darwin |
| Linux | `linuxX64`, `linuxArm64` | Curl |
| Windows | `mingwX64` | WinHttp |
| JavaScript | `js` (browser, Node.js) | Ktor's JS engine |
| Wasm | `wasmJs` (browser, Node.js) | Ktor's JS engine |

The library doesn't bring an engine: add one to your app and pass your own `HttpClient`. The ones
above are what the examples use, any other that Ktor has for the target works too.

Not supported: Intel Macs (`macosX64`), `tvosX64`, `watchosX64` and `watchosArm32`, which Kotlin no
longer compiles, the Android NDK targets, which Kotlin has deprecated, and WASI.

## Examples

[`examples`](examples) has a small program for each kind of platform: desktop, Android, browser,
Node.js, native Linux, Windows and macOS, and Apple devices.

## Implement

Releases are on [JitPack](https://jitpack.io/#knighthat/song-recognizer), one tag a day named
`vYYYY.MM.DD` when something changed. Take the newest from the
[releases](https://github.com/knighthat/song-recognizer/releases).

Add the repository, in `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

Then the library. In a Kotlin Multiplatform project, once, in the common source set:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.github.knighthat:song-recognizer:<version>")
        }
    }
}
```

In an Android or a JVM only project, the same line goes in `dependencies { }`.

JitPack builds on Linux, so there are no Apple artifacts (iOS, macOS, tvOS and watchOS). The
group is `com.github.knighthat`, not `me.knighthat`.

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
