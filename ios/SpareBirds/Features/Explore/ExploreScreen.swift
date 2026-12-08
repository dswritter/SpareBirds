import SwiftUI

/// Screen 3: the swipe stack fed by `slots_nearby`.
struct ExploreScreen: View {
    @Environment(AppModel.self) private var app
    @State private var model = ExploreModel()
    @State private var drag: CGSize = .zero
    @State private var detail: NearbySlot?
    @State private var showFilters = false
    @State private var booking = false
    var preloaded: [NearbySlot]?

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                topBar
                if !app.isSignedIn { guestBanner }
                content
            }
            .background(SpareBirdsColor.ground.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(item: $detail) { s in SlotDetailScreen(slotID: s.id, summary: s) }
            .sheet(isPresented: $showFilters) {
                ExploreFilterSheet(window: $model.window) { Task { await model.load(app: app) } }
            }
        }
        .task(id: app.dataVersion) {
            if let preloaded { model.slots = preloaded; model.state = .loaded; return }
            await model.load(app: app)
        }
        .onChange(of: app.location.status) { _, _ in Task { await model.load(app: app) } }
    }

    // MARK: Chrome

    private var topBar: some View {
        HStack {
            Wordmark(size: 22, onLight: true)
            Spacer()
            Button { showFilters = true } label: {
                Label(filterSummary, systemImage: "slider.horizontal.3")
                    .labelStyle(TightLabel(spacing: 6))
            }
            .buttonStyle(.ghostSmall)
            .accessibilityLabel("Filters: \(filterSummary)")
        }
        .padding(.horizontal, 20).padding(.top, 6).padding(.bottom, 10)
    }

    private var filterSummary: String {
        let p = app.preferences
        let place = switch p.scope {
        case .nearby: model.fellBackToCity ? app.cityForExplore : "\(p.radiusKm) km"
        case .city: app.cityForExplore
        case .remote: "Remote only"
        }
        return "\(place)\(p.scope != .remote && p.includeRemote ? " + remote" : "") · \(model.window.label)"
    }

    private var guestBanner: some View {
        HStack(spacing: 10) {
            Image(systemName: "eye").font(.system(size: 14, weight: .semibold)).accessibilityHidden(true)
            Text("Browsing as a guest").font(Typeface.hind(13.5, .medium))
            Spacer()
            Button { app.gate = GateRequest(action: .viewMine) } label: {
                Text("Sign in").font(Typeface.hind(13.5, .semibold)).underline().foregroundStyle(SpareBirdsColor.board)
            }
            .minTouchTarget()
        }
        .foregroundStyle(SpareBirdsColor.yellowInk)
        .padding(.horizontal, 20)
        .frame(minHeight: 38)
        .background(Palette.guest)
    }

    // MARK: Content

    @ViewBuilder private var content: some View {
        if !app.isConfigured, preloaded == nil {
            VStack { BackendNotConfigured(); Spacer() }.padding(20)
        } else {
            VStack(spacing: 0) {
                if app.preferences.scope == .nearby, app.location.isUndetermined, preloaded == nil {
                    Notice(icon: "location", text: "Showing all of \(app.cityForExplore). See slots closest to you?",
                           actionTitle: "Use my location") { app.location.requestPermission() }
                        .padding(.bottom, 10)
                }
                switch model.state {
                case .idle:
                    Spacer(); ProgressView("Finding slots…").font(Typeface.body); Spacer()
                case .loading where model.slots.isEmpty:
                    Spacer(); ProgressView("Finding slots…").font(Typeface.body); Spacer()
                case .failed(let msg):
                    EmptyState(icon: "wifi.exclamationmark", title: "Couldn't load slots", message: msg, actionTitle: "Try again") {
                        Task { await model.load(app: app) }
                    }
                    Spacer()
                default:
                    if let current = model.current {
                        HStack(alignment: .firstTextBaseline) {
                            Text(ExploreModel.dayTitle(current.startsAt)).font(Typeface.hind(17, .bold)).foregroundStyle(SpareBirdsColor.ink)
                                .accessibilityAddTraits(.isHeader)
                            Spacer()
                            Text("\(model.index + 1) of \(model.slots.count)").font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
                        }
                        stack.padding(.top, 6)
                        actions
                    } else {
                        emptyFeed
                    }
                }
            }
            .padding(.horizontal, 20)
            .padding(.top, 12)
        }
    }

    private var emptyFeed: some View {
        VStack {
            Spacer()
            EmptyState(
                icon: "calendar.badge.clock",
                title: model.slots.isEmpty ? "Nothing up for grabs here yet" : "You've seen them all",
                message: model.window == .weekend ? "Try the next two weeks, or widen your distance." : "Widen your distance or add work types in Preferences.",
                actionTitle: model.window == .weekend ? "Show next 2 weeks" : "Start over"
            ) {
                if model.window == .weekend { model.window = .twoWeeks; Task { await model.load(app: app) } }
                else { model.index = 0 }
            }
            Spacer()
        }
    }

    // MARK: Card stack

    private var stack: some View {
        GeometryReader { geo in
            ZStack(alignment: .top) {
                ForEach(Array(model.remaining.enumerated()).reversed(), id: \.element.id) { depth, slot in
                    if depth == 0 {
                        SlotCard(slot: slot, reasons: ExploreModel.reasons(for: slot, prefs: app.preferences))
                            .rotationEffect(.degrees(-1.5 + Double(drag.width) / 22))
                            .offset(drag)
                            .overlay(alignment: .top) { swipeHint }
                            .gesture(dragGesture(slot))
                            .onTapGesture { detail = slot }
                            .accessibilityElement(children: .combine)
                            .accessibilityHint("Double-tap for details. Swipe actions: book, skip, save.")
                            .accessibilityAction(named: "Book") { Task { await book(slot) } }
                            .accessibilityAction(named: "Skip") { skip() }
                            .accessibilityAction(named: "Save") { save(slot) }
                            .accessibilityAddTraits(.isButton)
                    } else {
                        BackCard(slot: slot)
                            .scaleEffect(depth == 1 ? 0.95 : 0.9, anchor: .top)
                            .offset(y: depth == 1 ? 14 : 28)
                            .opacity(depth == 1 ? 0.85 : 0.55)
                            .accessibilityHidden(true)
                    }
                }
            }
            .frame(width: geo.size.width, alignment: .top)
        }
    }

    @ViewBuilder private var swipeHint: some View {
        if abs(drag.width) > 40 {
            let book = drag.width > 0
            Text(book ? (app.isBusiness ? "CAN'T BOOK" : "BOOK") : "SKIP")
                .font(Typeface.slab(22))
                .foregroundStyle(book ? SpareBirdsColor.ok : SpareBirdsColor.bad)
                .padding(.horizontal, 12).padding(.vertical, 6)
                .overlay(RoundedRectangle(cornerRadius: 8).strokeBorder(book ? SpareBirdsColor.ok : SpareBirdsColor.bad, lineWidth: 3))
                .rotationEffect(.degrees(book ? -12 : 12))
                .opacity(min(1, (abs(drag.width) - 40) / 60))
                .padding(.top, 70)
                .accessibilityHidden(true)
        }
    }

    private func dragGesture(_ slot: NearbySlot) -> some Gesture {
        DragGesture(minimumDistance: 12)
            .onChanged { drag = $0.translation }
            .onEnded { v in
                let w = v.translation.width + v.predictedEndTranslation.width * 0.25
                if w > 120 {
                    withAnimation(.snappy) { drag = .zero }
                    Task { await book(slot) }
                } else if w < -120 {
                    withAnimation(.easeOut(duration: 0.2)) { drag = CGSize(width: -600, height: v.translation.height) }
                    Task { try? await Task.sleep(for: .milliseconds(200)); skip(); drag = .zero }
                } else {
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { drag = .zero }
                }
            }
    }

    // MARK: Buttons

    private var actions: some View {
        HStack(spacing: 22) {
            RoundAction(icon: "xmark", label: "Skip", tint: SpareBirdsColor.bad) { skip() }
            if app.isBusiness {
                VStack(spacing: 6) {
                    Text("Business accounts can't book slots").font(Typeface.hind(13, .semibold)).foregroundStyle(SpareBirdsColor.ink3)
                        .multilineTextAlignment(.center).frame(width: 120, height: 72)
                }
            } else {
                RoundAction(icon: "checkmark", label: "Book", tint: .white, fill: SpareBirdsColor.board, size: 72, busy: booking) {
                    if let s = model.current { Task { await book(s) } }
                }
            }
            RoundAction(icon: model.current.map { app.isSaved($0.id) } == true ? "bookmark.fill" : "bookmark",
                        label: "Save", tint: SpareBirdsColor.board) {
                if let s = model.current { save(s) }
            }
        }
        .padding(.vertical, 12)
    }

    private func skip() { withAnimation(.snappy) { model.advance() } }

    private func save(_ s: NearbySlot) {
        guard app.requireSignIn(for: .save(SlotContext(s))) else { return }
        app.toggleSave(s.id)
    }

    private func book(_ s: NearbySlot) async {
        if app.isBusiness { app.show(.server(.businessCannotApply)); return }
        booking = true
        let ok = await app.book(SlotContext(s))
        booking = false
        if ok { withAnimation(.snappy) { model.advance() } }
    }
}

struct RoundAction: View {
    let icon: String
    let label: String
    var tint: Color
    var fill: Color = SpareBirdsColor.surface
    var size: CGFloat = 58
    var busy = false
    let action: () -> Void

    var body: some View {
        VStack(spacing: 6) {
            Button(action: action) {
                ZStack {
                    Circle().fill(fill).shadow(color: SpareBirdsColor.ink.opacity(0.3), radius: 8, y: 6)
                    if busy { ProgressView().tint(tint) }
                    else { Image(systemName: icon).font(.system(size: size > 60 ? 30 : 23, weight: .bold)).foregroundStyle(tint) }
                }
                .frame(width: size, height: size)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(label)
            Text(label).font(Typeface.hind(12, .semibold)).foregroundStyle(SpareBirdsColor.ink3).accessibilityHidden(true)
        }
    }
}

/// The front card (mockup `.card.front`).
struct SlotCard: View {
    let slot: NearbySlot
    var reasons: [String] = []

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Board(text: Fmt.board(slot.startsAt, slot.endsAt), category: slot.category, style: .xl,
                  spoken: Fmt.spokenRange(slot.startsAt, slot.endsAt))
            Text(slot.title)
                .font(Typeface.hind(22, .bold, relativeTo: .title2)).tracking(-0.2)
                .foregroundStyle(SpareBirdsColor.ink)
                .padding(.top, 16).padding(.bottom, 4)
                .fixedSize(horizontal: false, vertical: true)
            HStack(spacing: 5) {
                Image(systemName: slot.isRemote ? "globe" : "mappin.and.ellipse").foregroundStyle(SpareBirdsColor.ink3)
                Text(placeLine).lineLimit(1)
            }
            .font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink2).padding(.top, 2)
            HStack(alignment: .center) {
                Text(Fmt.rupees(slot.payPerPerson)).font(Typeface.hind(26, .bold, relativeTo: .title)).foregroundStyle(SpareBirdsColor.ink)
                    .accessibilityLabel("\(Fmt.rupees(slot.payPerPerson)) each")
                Spacer()
                PosterByline(name: slot.posterName, isBusiness: slot.posterIsBusiness, verified: slot.posterVerified)
            }
            .padding(.top, 14)
            if !reasons.isEmpty {
                VStack(alignment: .leading, spacing: 6) {
                    ForEach(reasons, id: \.self) { r in
                        Label(r, systemImage: "checkmark").labelStyle(TightLabel(spacing: 8))
                            .font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink2)
                    }
                }
                .tint(SpareBirdsColor.ok)
                .padding(.top, 14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .overlay(alignment: .top) {
                    Line().stroke(style: StrokeStyle(lineWidth: 1, dash: [4, 3])).foregroundStyle(SpareBirdsColor.line2).frame(height: 1)
                }
                .padding(.top, 14)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .shadow(color: SpareBirdsColor.ink.opacity(0.06), radius: 2, y: 2)
        .shadow(color: SpareBirdsColor.ink.opacity(0.25), radius: 20, y: 18)
    }

    private var placeLine: String {
        if slot.isRemote { return "From home" }
        let d = Fmt.distance(meters: slot.distanceM)
        return [d, slot.areaText ?? slot.city].compactMap { $0 }.joined(separator: " · ")
    }
}

struct Line: Shape {
    func path(in r: CGRect) -> Path { Path { p in p.move(to: .zero); p.addLine(to: CGPoint(x: r.width, y: 0)) } }
}

private struct BackCard: View {
    let slot: NearbySlot
    var body: some View {
        VStack(alignment: .leading) {
            Board(text: Fmt.range(slot.startsAt, slot.endsAt), category: slot.category)
            Spacer()
        }
        .padding(18)
        .frame(maxWidth: .infinity, minHeight: 260, alignment: .topLeading)
        .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        .shadow(color: SpareBirdsColor.ink.opacity(0.2), radius: 16, y: 14)
    }
}

struct PosterByline: View {
    let name: String
    let isBusiness: Bool
    let verified: Bool
    var body: some View {
        HStack(spacing: 6) {
            Avatar(name: name, square: isBusiness, size: 22)
            Text(name).font(Typeface.hind(13.5, .medium)).foregroundStyle(SpareBirdsColor.ink2).lineLimit(1)
            if isBusiness { Tag(text: "Business", kind: .biz) }
            else if verified { Verified(text: "verified") }
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Posted by \(name)\(isBusiness ? ", business" : "")\(verified ? ", ID verified" : "")")
    }
}

/// Explore window and a shortcut to full preferences.
struct ExploreFilterSheet: View {
    @Binding var window: ExploreWindow
    let onChange: () -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(AppModel.self) private var app
    @State private var showPrefs = false

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            Text("Up for grabs").font(Typeface.heading).accessibilityAddTraits(.isHeader)
            Segmented(options: ExploreWindow.allCases, selection: $window, label: \.label, accessibilityName: "When")
            Button { showPrefs = true } label: {
                HStack {
                    Image(systemName: "slider.horizontal.3")
                    Text("Distance, availability, work types")
                    Spacer()
                    Image(systemName: "chevron.right").foregroundStyle(SpareBirdsColor.ink3)
                }
                .font(Typeface.hind(15, .medium)).foregroundStyle(SpareBirdsColor.ink)
                .frame(minHeight: 44)
            }
            Button("Done") { onChange(); dismiss() }.buttonStyle(.primaryFull)
        }
        .padding(20)
        .presentationDetents([.height(300)])
        .fullScreenCover(isPresented: $showPrefs) {
            PreferencesScreen(onboarding: false) { showPrefs = false; onChange(); dismiss() }
        }
    }
}
