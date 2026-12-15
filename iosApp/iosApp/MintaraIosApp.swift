import SwiftUI
import ComposeApp

@main
struct MintaraIosApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea(.keyboard)
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.createMainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
