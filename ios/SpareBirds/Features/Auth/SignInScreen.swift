import SwiftUI

/// Screen 1: sign up / log in, with "Skip for now, just look around".
struct SignInScreen: View {
    @Environment(AppModel.self) private var model

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                hero
                VStack(alignment: .leading, spacing: 0) {
                    if !model.isConfigured { BackendNotConfigured().padding(.bottom, 14) }
                    AuthForm(layout: .full)
                }
                .padding(18)
                .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                .cardShadow()
                .padding(.horizontal, 20)
                .padding(.top, -16)

                Button { model.skipSignIn() } label: { LinkText(text: "Skip for now, just look around") }
                    .minTouchTarget()
                    .padding(.top, 12)
                    .padding(.bottom, 30)
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .background(alignment: .top) {
            VStack(spacing: 0) { SpareBirdsColor.board.frame(height: 275); SpareBirdsColor.ground }.ignoresSafeArea()
        }
        .background(SpareBirdsColor.ground)
    }

    private var hero: some View {
        VStack(alignment: .leading, spacing: 0) {
            Image("LogoMarkOnDark").resizable().scaledToFit().frame(width: 72, height: 72).accessibilityHidden(true)
                .padding(.bottom, 6)
            Wordmark(size: 34)
            Text("Weekend and time-slot work near you. Pick up a slot, or post one.")
                .font(Typeface.hind(16)).foregroundStyle(Palette.onBoardSoft)
                .frame(maxWidth: 290, alignment: .leading)
                .padding(.top, 10)
            HStack(spacing: 8) {
                Board(text: "SAT 10–2", category: .promo, style: .sm)
                Board(text: "SUN 8–1", category: .events, style: .sm)
                Board(text: "TUE 7–9 PM", category: .remote, style: .sm)
            }
            .padding(.top, 18)
            .accessibilityHidden(true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 20)
        .padding(.top, 26)
        .padding(.bottom, 30)
        .background(SpareBirdsColor.board)
    }
}
