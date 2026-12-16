import SwiftUI
import SongRecognizerExample

// A screen for an iOS, macOS, tvOS or watchOS app. It looks up a `clip.pcm` added to the app's
// resources: raw 16 kHz, mono, 16-bit samples, see the README.
struct ContentView: View {

    private let demo = SongRecognizerDemo()

    @State private var status = "Ready"

    var body: some View {
        VStack(spacing: 12) {
            Button("Recognize") {
                guard let url = Bundle.main.url(forResource: "clip", withExtension: "pcm"),
                      let clip = try? Data(contentsOf: url) else {
                    status = "Add clip.pcm to the app's resources"
                    return
                }
                status = "Recognizing"
                demo.recognize(clip: clip) { status = $0 }
            }
            Text(status)
        }
        .padding()
    }
}
