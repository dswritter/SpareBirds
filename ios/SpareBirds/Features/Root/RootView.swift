import SwiftUI

struct RootView: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        @Bindable var app = app
        Group {
            switch app.phase {
            case .welcome: SignInScreen()
            case .preferences: PreferencesScreen(onboarding: true)
            case .main: MainTabs()
            }
        }
        .sheet(item: $app.gate) { SignInGateSheet(request: $0) }
        .overlay(alignment: .top) { ToastView() }
        .tint(SpareBirdsColor.board)
        .font(Typeface.body)
        .foregroundStyle(SpareBirdsColor.ink)
    }
}

/// Explore · My slots · Post (centre, yellow) · Community · Profile.
/// A `TabView` keeps each tab's state; the bar itself is drawn to match the design.
struct MainTabs: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        @Bindable var app = app
        VStack(spacing: 0) {
            TabView(selection: $app.tab) {
                ExploreScreen().tag(AppTab.explore).toolbar(.hidden, for: .tabBar)
                MySlotsScreen().tag(AppTab.mySlots).toolbar(.hidden, for: .tabBar)
                CommunityScreen().tag(AppTab.community).toolbar(.hidden, for: .tabBar)
                ProfileScreen().tag(AppTab.profile).toolbar(.hidden, for: .tabBar)
            }
            SlotTabBar()
        }
        .ignoresSafeArea(.keyboard)
        .fullScreenCover(isPresented: $app.showPostComposer) { PostSlotScreen() }
    }
}

struct SlotTabBar: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        HStack(alignment: .bottom, spacing: 0) {
            ForEach(AppTab.allCases, id: \.self) { t in
                if t == .post { postButton } else { item(t) }
            }
        }
        .padding(.horizontal, 6)
        .padding(.top, 8)
        .padding(.bottom, 2)
        .background(SpareBirdsColor.surface.ignoresSafeArea(edges: .bottom))
        .overlay(alignment: .top) { Rectangle().fill(SpareBirdsColor.line).frame(height: 1) }
    }

    private func item(_ t: AppTab) -> some View {
        let on = app.tab == t
        return Button { app.tab = t } label: {
            VStack(spacing: 3) {
                Image(systemName: on ? t.icon + ".fill" : t.icon)
                    .symbolRenderingMode(.monochrome)
                    .font(.system(size: 20, weight: .regular))
                    .frame(height: 24)
                Text(t.title).font(Typeface.hind(11.5, .semibold, relativeTo: .caption2)).lineLimit(1).minimumScaleFactor(0.8)
            }
            .foregroundStyle(on ? SpareBirdsColor.board : SpareBirdsColor.ink3)
            .frame(maxWidth: .infinity, minHeight: 48)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(t.title)
        .accessibilityAddTraits(on ? [.isSelected, .isButton] : .isButton)
    }

    private var postButton: some View {
        Button { app.openPost() } label: {
            VStack(spacing: 3) {
                Image(systemName: "plus")
                    .font(.system(size: 22, weight: .bold))
                    .foregroundStyle(SpareBirdsColor.yellowInk)
                    .frame(width: 48, height: 48)
                    .background(SpareBirdsColor.yellow, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .shadow(color: Color(hex: 0x3A2A00).opacity(0.45), radius: 9, y: 8)
                    .padding(.top, -22)
                Text("Post").font(Typeface.hind(11.5, .semibold, relativeTo: .caption2)).foregroundStyle(SpareBirdsColor.ink3)
            }
            .frame(maxWidth: .infinity, minHeight: 48)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Post a slot")
    }
}

struct ToastView: View {
    @Environment(AppModel.self) private var app

    var body: some View {
        if let t = app.toast {
            HStack(spacing: 10) {
                Image(systemName: t.isError ? "exclamationmark.circle.fill" : "checkmark.circle.fill")
                    .foregroundStyle(t.isError ? SpareBirdsColor.bad : SpareBirdsColor.ok)
                Text(t.text).font(Typeface.hind(14.5, .medium)).foregroundStyle(SpareBirdsColor.ink)
                Spacer(minLength: 0)
            }
            .padding(14)
            .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .cardShadow()
            .padding(.horizontal, 16)
            .padding(.top, 6)
            .transition(.move(edge: .top).combined(with: .opacity))
            .onTapGesture { app.toast = nil }
            .task(id: t.id) {
                UIAccessibility.post(notification: .announcement, argument: t.text)
                try? await Task.sleep(for: .seconds(3.5))
                withAnimation { if app.toast?.id == t.id { app.toast = nil } }
            }
            .accessibilityAddTraits(.isStaticText)
        }
    }
}
