import GoogleSignIn
import Supabase
import SwiftUI

@main
struct SlotwalaApp: App {
    @State private var model: AppModel

    init() {
        #if DEBUG
        if let demo = DemoLaunch.fromArguments() {
            _model = State(initialValue: demo.model)
            return
        }
        #endif
        let config = AppConfig.load()
        let service: (any SlotwalaService)? = config.map(LiveService.init(config:))
        _model = State(initialValue: AppModel(service: service, config: config))
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(model)
                .onAppear { model.start() }
                .onOpenURL { url in
                    if GIDSignIn.sharedInstance.handle(url) { return }
                    // slotwala://auth-callback (email magic links / OAuth redirects).
                    if url.scheme == "slotwala", let live = model.service as? LiveService {
                        Task {
                            _ = try? await live.client.auth.session(from: url)
                            await model.didSignIn()
                        }
                    }
                }
        }
    }

}
