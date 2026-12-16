# Examples

One small program for each kind of platform. They all do the same: get 12 seconds of a song, ask
Shazam what it is, and show the answer. They run against the library in the folder above, so they
always match its code. An app of your own depends on `me.knighthat:song-recognizer` instead.

| Example | Platform | Shows |
|---|---|---|
| [`jvm`](jvm) | Desktop, server | Recording from the microphone, or decoding a file with ffmpeg |
| [`android`](android) | Android | A screen, the microphone permission and `AudioRecord` |
| [`web`](web) | Browser, as JavaScript and Wasm | A page that takes a raw clip |
| [`node`](node) | Node.js | Reading a raw clip from a file |
| [`native`](native) | Linux, Windows, macOS without a JVM | A console program that reads a raw clip |
| [`apple`](apple) | iOS, macOS, tvOS, watchOS | What Swift sees of the library, and a SwiftUI screen |

## A song to try

`jvm` takes any file ffmpeg can read, and listens to the microphone without one:

```
SONG_RECOGNIZER_FILE=/path/to/song.opus ../gradlew :jvm:run
```

`web`, `node`, `native` and `apple` take a raw clip: 16 kHz, mono, 16-bit little-endian. ffmpeg
makes one:

```
ffmpeg -i song.opus -t 12 -f s16le -ac 1 -ar 16000 clip.pcm
```

## Running them

From this folder, with the wrapper of the library. Paths in the environment are absolute:

```
../gradlew :jvm:run                        # desktop
../gradlew :android:installDebug           # a connected device or emulator
../gradlew :web:jsBrowserDevelopmentRun    # or :web:wasmJsBrowserDevelopmentRun
SONG_RECOGNIZER_PCM=$PWD/clip.pcm ../gradlew :node:jsNodeProductionRun
SONG_RECOGNIZER_PCM=$PWD/clip.pcm ../gradlew :native:runDebugExecutableLinuxX64   # or MingwX64, MacosArm64
../gradlew :apple:linkDebugFrameworkIosSimulatorArm64   # on a Mac
```

## Not tried

These were written against the library. None of them was run against Shazam.

- `native` and `apple` have never been compiled.
- `apple` has no Xcode project. Make an app in Xcode, add `swift/ContentView.swift` and a `clip.pcm`,
  and build the framework with a run script phase that calls
  `:apple:embedAndSignAppleFrameworkForXcode`.
- `web` has never been opened in a browser, and Shazam has to allow requests from the page's origin
  (CORS) for it to work.
