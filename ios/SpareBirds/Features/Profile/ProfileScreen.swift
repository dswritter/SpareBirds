import SwiftUI

@MainActor @Observable
final class ProfileModel {
    var stats: ProfileStats = .empty
    var month: Earnings = .zero
    var weeks: [(label: String, amount: Int, isNow: Bool)] = []
    var history: [HistoryItem] = []
    var regulars: [SavedWorker] = []
    var posted: [PostedSlot] = []
    var error: String?

    func load(app: AppModel) async {
        guard let service = app.service, let me = app.userID else { return }
        do {
            let (mStart, mEnd) = Fmt.monthBounds()
            async let s = service.profileStats(me)
            async let e = service.myEarnings(from: mStart, to: mEnd)
            stats = try await s
            month = try await e
            if app.isBusiness {
                regulars = (try? await service.savedWorkers()) ?? []
                posted = (try? await service.myPostedSlots()) ?? []
            } else {
                history = (try? await service.history(limit: 10)) ?? []
                weeks = await lastFourWeeks(service)
            }
        } catch { self.error = AppError.from(error).message }
    }

    private func lastFourWeeks(_ service: any SpareBirdsService) async -> [(String, Int, Bool)] {
        let cal = Fmt.calendar
        guard let thisWeek = cal.dateInterval(of: .weekOfYear, for: .now) else { return [] }
        var out: [(String, Int, Bool)] = []
        for back in (0..<4).reversed() {
            let start = cal.date(byAdding: .weekOfYear, value: -back, to: thisWeek.start)!
            let end = cal.date(byAdding: .weekOfYear, value: 1, to: start)!
            let e = (try? await service.myEarnings(from: start, to: end)) ?? .zero
            let f = DateFormatter(); f.locale = Locale(identifier: "en_US_POSIX"); f.timeZone = Fmt.ist; f.dateFormat = "MMM d"
            out.append((back == 0 ? "This wk" : f.string(from: start), e.earned + e.awaiting, back == 0))
        }
        return out
    }

    // Business numbers derived from the poster's own applications (RLS lets a poster read them).
    var paidOnTimeRate: Int? {
        let done = posted.flatMap(\.applications).filter { $0.status == .completed }
        guard !done.isEmpty else { return nil }
        return Int((Double(done.filter { $0.paymentStatus != .unpaid }.count) / Double(done.count) * 100).rounded())
    }
    var monthSlots: [PostedSlot] {
        let (a, b) = Fmt.monthBounds()
        return posted.filter { $0.startsAt >= a && $0.startsAt < b && $0.applications.contains { $0.status == .completed } }
    }
    var monthPeople: Int { monthSlots.flatMap(\.applications).filter { $0.status == .completed }.count }
    var openThisWeekend: Int {
        let (a, b) = Fmt.weekendBounds()
        return posted.filter { ($0.status == .open || $0.status == .full) && $0.startsAt >= a && $0.startsAt < b }.count
    }
}

/// Screens 8 and 9: Profile for a person (earnings) or a business (spend, regulars).
struct ProfileScreen: View {
    @Environment(AppModel.self) private var app
    @State private var model = ProfileModel()
    @State private var showSettings = false
    @State private var prefsPage: Int?
    var preloaded: ProfileModel?

    private var m: ProfileModel { preloaded ?? model }

    var body: some View {
        Group {
            if let p = app.profile {
                ScrollView {
                    VStack(spacing: 0) {
                        header(p)
                        VStack(spacing: 12) {
                            if p.isBusiness { businessBody(p) } else { personBody }
                        }
                        .padding(.horizontal, 20).padding(.top, -12).padding(.bottom, 24)
                    }
                }
                .background(alignment: .top) {
                    VStack(spacing: 0) { SpareBirdsColor.board.frame(height: 300); SpareBirdsColor.ground }.ignoresSafeArea()
                }
                .refreshable { await model.load(app: app) }
            } else if !app.isConfigured {
                VStack { BackendNotConfigured(); Spacer() }.padding(20)
            } else {
                EmptyState(icon: "person.crop.circle", title: "Your profile",
                           message: "Sign in to see your show-up rate, earnings and settings.", actionTitle: "Sign in") {
                    app.gate = GateRequest(action: .viewMine)
                }
                .frame(maxHeight: .infinity)
            }
        }
        .background(SpareBirdsColor.ground.ignoresSafeArea())
        .task(id: "\(app.dataVersion)-\(app.profile?.id.uuidString ?? "")") { if preloaded == nil { await model.load(app: app) } }
        .sheet(isPresented: $showSettings) { SettingsSheet() }
        .fullScreenCover(item: Binding(get: { prefsPage.map { PageID(id: $0) } }, set: { prefsPage = $0?.id })) { page in
            PreferencesScreen(onboarding: false, startPage: page.id) { prefsPage = nil }
        }
    }

    private struct PageID: Identifiable { let id: Int }

    // MARK: Header

    private func header(_ p: Profile) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Spacer()
                Button { showSettings = true } label: {
                    Image(systemName: "gearshape").font(.system(size: 20)).foregroundStyle(Palette.gear).minTouchTarget()
                }
                .accessibilityLabel("Settings")
            }
            HStack(spacing: 14) {
                Avatar(name: p.displayName, square: p.isBusiness, size: 58, ring: SpareBirdsColor.yellow)
                VStack(alignment: .leading, spacing: 2) {
                    Text(p.displayName).font(Typeface.hind(21, .bold, relativeTo: .title2)).foregroundStyle(.white)
                        .accessibilityAddTraits(.isHeader)
                    Text(subline(p)).font(Typeface.hind(13.5)).foregroundStyle(Palette.onBoardSoft)
                    if p.idVerified { Verified(text: p.isBusiness ? "Business verified" : "ID & phone verified", onBoard: true) }
                    else { Text("Phone verified").font(Typeface.hind(13, .semibold)).foregroundStyle(Palette.onBoardOK) }
                }
            }
        }
        .padding(.horizontal, 20).padding(.top, 0).padding(.bottom, 22)
        .background(SpareBirdsColor.board)
    }

    private func subline(_ p: Profile) -> String {
        if p.isBusiness { return [p.homeArea, "business account"].compactMap { $0 }.joined(separator: " · ") }
        let since = p.createdAt.map { "since \(Fmt.month($0, withYear: true))" }
        return [p.homeArea, since].compactMap { $0 }.joined(separator: " · ")
    }

    // MARK: Person

    @ViewBuilder private var personBody: some View {
        let s = m.stats
        box {
            Stats4(items: [
                (s.showUpRate.map { "\(Int($0))%" } ?? "New", "Show-up", true),
                ("\(s.slotsDone)", "Done", false),
                (s.ratingAvg.map { String(format: "%.1f", $0) } ?? "–", "Rating", false),
                ("\(s.slotsPosted)", "Posted", false),
            ])
        }
        box {
            BoxTitle(text: "Earnings · \(Fmt.month(.now))")
            HStack(alignment: .firstTextBaseline) {
                Text(Fmt.rupees(m.month.earned)).font(Typeface.slab(40, relativeTo: .largeTitle)).foregroundStyle(SpareBirdsColor.ink)
                    .minimumScaleFactor(0.6).lineLimit(1)
                Spacer()
                Text("\(m.month.earnedSlots) slot\(m.month.earnedSlots == 1 ? "" : "s")").font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
            }
            .accessibilityElement(children: .combine)
            if !m.weeks.isEmpty { WeekBars(weeks: m.weeks).frame(height: 70).padding(.top, 10) }
            Text(earningsHint).font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3).padding(.top, 8)
        }
        box {
            BoxTitle(text: "Last 10 slots")
            if m.history.isEmpty {
                Text("Your finished slots show up here as boards.").font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink3)
            } else {
                FlowLayout(spacing: 5) {
                    ForEach(m.history) { h in
                        let day = Fmt.weekdayShort(h.slot.startsAt)
                        if h.status == .completed {
                            Board(text: day, category: h.slot.category, style: .xs, spoken: "\(day), \(h.slot.title), done")
                        } else {
                            Text(day).font(Typeface.hind(11, .semibold)).strikethrough()
                                .foregroundStyle(SpareBirdsColor.bad)
                                .padding(.horizontal, 7).padding(.vertical, 6)
                                .background(Palette.soft, in: RoundedRectangle(cornerRadius: 5))
                                .overlay(RoundedRectangle(cornerRadius: 5).strokeBorder(Palette.missLine, lineWidth: 1.5))
                                .accessibilityLabel("\(day), \(h.slot.title), \(h.status == .noShow ? "missed" : "cancelled late")")
                        }
                    }
                }
            }
        }
        VStack(spacing: 0) {
            SetRow(icon: "slider.horizontal.3", title: "Preferences", value: prefsSummary) { prefsPage = 1 }
            SetRow(icon: "calendar", title: "Availability", value: AvailabilityGrid(app.preferences.availability).summary) { prefsPage = 0 }
        }
        .padding(.horizontal, 14).padding(.vertical, 4)
        .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .cardShadow()
    }

    private var earningsHint: String {
        var parts: [String] = []
        if m.month.awaiting > 0 { parts.append("\(Fmt.rupees(m.month.awaiting)) awaiting payment") }
        if m.month.expected > 0 { parts.append("\(Fmt.rupees(m.month.expected)) booked ahead") }
        if m.month.paidOut > 0 { parts.append("\(Fmt.rupees(m.month.paidOut)) paid out on your posts") }
        return parts.isEmpty ? "Recorded as slots are marked complete. Pay is settled directly with the poster." : parts.joined(separator: " · ")
    }

    private var prefsSummary: String {
        let p = app.preferences
        let place = switch p.scope {
        case .nearby: "\(p.radiusKm) km"
        case .city: app.cityForExplore
        case .remote: "remote only"
        }
        let remote = p.scope != .remote && p.includeRemote ? " + remote" : ""
        return "\(place)\(remote) · \(AvailabilityGrid(p.availability).summary)"
    }

    // MARK: Business

    @ViewBuilder private func businessBody(_ p: Profile) -> some View {
        let s = m.stats
        box {
            Stats4(items: [
                ("\(s.slotsPosted)", "Slots posted", false),
                (m.paidOnTimeRate.map { "\($0)%" } ?? "–", "Paid on time", true),
                (s.ratingAvg.map { String(format: "%.1f", $0) } ?? "–", "From workers", false),
                ("\(m.regulars.count)", "Regulars", false),
            ])
        }
        box {
            BoxTitle(text: "Spent on slots · \(Fmt.month(.now))")
            HStack(alignment: .firstTextBaseline) {
                Text(Fmt.rupees(m.month.paidOut)).font(Typeface.slab(40, relativeTo: .largeTitle)).foregroundStyle(SpareBirdsColor.ink)
                    .minimumScaleFactor(0.6).lineLimit(1)
                Spacer()
                Text("\(m.monthSlots.count) slots · \(m.monthPeople) people").font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
            }
            .accessibilityElement(children: .combine)
            Text(spendHint).font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3).padding(.top, 6)
        }
        box {
            BoxTitle(text: "Your regulars")
            if m.regulars.isEmpty {
                Text("Save people after a slot to offer them your next one first.").font(Typeface.hind(13.5)).foregroundStyle(SpareBirdsColor.ink3)
            } else {
                HStack(spacing: 10) {
                    ForEach(m.regulars.prefix(4)) { r in Avatar(name: r.worker.displayName, size: 30) }
                    Text("Offer your next slot to them first").font(Typeface.hind(13.5)).foregroundStyle(SpareBirdsColor.ink3)
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel("Regulars: " + m.regulars.prefix(4).map(\.worker.displayName).joined(separator: ", "))
            }
        }
        VStack(spacing: 0) {
            SetRow(icon: "storefront", title: "Business details", value: p.businessName ?? p.displayName) { showSettings = true }
            SetRow(icon: "person.text.rectangle", title: "Account type", value: "Business · posts only", action: nil)
        }
        .padding(.horizontal, 14).padding(.vertical, 4)
        .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .cardShadow()
    }

    private var spendHint: String {
        var parts: [String] = []
        if m.monthPeople > 0 { parts.append("\(Fmt.rupees(m.month.paidOut / max(m.monthPeople, 1))) average per person") }
        parts.append("\(m.openThisWeekend) slot\(m.openThisWeekend == 1 ? "" : "s") open this weekend")
        return parts.joined(separator: " · ")
    }

    private func box<C: View>(@ViewBuilder _ c: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 0) { c() }.surfaceCard()
    }
}

struct BoxTitle: View {
    let text: String
    var body: some View {
        Text(text.uppercased()).font(Typeface.hind(12.5, .bold, relativeTo: .caption)).tracking(0.5)
            .foregroundStyle(SpareBirdsColor.ink3).padding(.bottom, 10)
            .accessibilityAddTraits(.isHeader)
    }
}

struct Stats4: View {
    let items: [(value: String, label: String, ok: Bool)]
    var body: some View {
        HStack(spacing: 8) {
            ForEach(items.indices, id: \.self) { i in
                let it = items[i]
                VStack(spacing: 3) {
                    Text(it.value).font(Typeface.slab(18)).foregroundStyle(it.ok ? SpareBirdsColor.ok : SpareBirdsColor.board)
                        .lineLimit(1).minimumScaleFactor(0.6)
                    Text(it.label).font(Typeface.hind(12)).foregroundStyle(SpareBirdsColor.ink3).multilineTextAlignment(.center)
                        .lineLimit(2).minimumScaleFactor(0.8)
                }
                .frame(maxWidth: .infinity).padding(.vertical, 10).padding(.horizontal, 4)
                .background(Palette.soft, in: RoundedRectangle(cornerRadius: 10))
                .accessibilityElement(children: .combine)
            }
        }
    }
}

struct WeekBars: View {
    let weeks: [(label: String, amount: Int, isNow: Bool)]
    var body: some View {
        let top = max(weeks.map(\.amount).max() ?? 0, 1)
        HStack(alignment: .bottom, spacing: 8) {
            ForEach(weeks.indices, id: \.self) { i in
                let w = weeks[i]
                VStack(spacing: 6) {
                    GeometryReader { g in
                        VStack { Spacer(minLength: 0)
                            UnevenRoundedRectangle(topLeadingRadius: 7, bottomLeadingRadius: 3, bottomTrailingRadius: 3, topTrailingRadius: 7)
                                .fill(w.isNow ? SpareBirdsColor.board : Palette.gear)
                                .frame(height: max(4, g.size.height * CGFloat(w.amount) / CGFloat(top)))
                        }
                    }
                    Text(w.label).font(Typeface.hind(12, .semibold)).foregroundStyle(SpareBirdsColor.ink3)
                }
                .frame(maxWidth: .infinity)
                .accessibilityElement().accessibilityLabel("\(w.label): \(Fmt.rupees(w.amount))")
            }
        }
    }
}

struct SetRow: View {
    let icon: String
    let title: String
    let value: String
    var action: (() -> Void)?
    var body: some View {
        Button { action?() } label: {
            HStack(spacing: 12) {
                Image(systemName: icon).foregroundStyle(SpareBirdsColor.ink3).frame(width: 22)
                Text(title).font(Typeface.hind(15)).foregroundStyle(SpareBirdsColor.ink)
                Spacer()
                Text(value).font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink3).lineLimit(1)
                if action != nil { Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundStyle(SpareBirdsColor.ink3) }
            }
            .frame(minHeight: 48)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(action == nil)
        .overlay(alignment: .bottom) { Rectangle().fill(SpareBirdsColor.line).frame(height: 1).opacity(0.9) }
    }
}

/// Profile editing and sign-out.
struct SettingsSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var draft: Profile?
    @State private var skills = ""
    @State private var saving = false

    var body: some View {
        NavigationStack {
            Form {
                if let d = Binding($draft) {
                    Section(d.wrappedValue.isBusiness ? "Business" : "You") {
                        TextField(d.wrappedValue.isBusiness ? "Business name" : "Name", text: d.wrappedValue.isBusiness
                                  ? Binding(get: { d.wrappedValue.businessName ?? "" }, set: { d.wrappedValue.businessName = $0; d.wrappedValue.displayName = $0 })
                                  : d.displayName)
                        TextField("Area, e.g. Koramangala", text: Binding(get: { d.wrappedValue.homeArea ?? "" }, set: { d.wrappedValue.homeArea = $0 }))
                        TextField("City", text: Binding(get: { d.wrappedValue.city ?? "" }, set: { d.wrappedValue.city = $0 }))
                        TextField("About", text: Binding(get: { d.wrappedValue.bio ?? "" }, set: { d.wrappedValue.bio = $0 }), axis: .vertical)
                    }
                    if !d.wrappedValue.isBusiness {
                        Section("Skills (comma separated)") { TextField("Events, flyers, Class 8 maths", text: $skills) }
                    }
                    Section("Account") {
                        LabeledContent("Account type", value: d.wrappedValue.isBusiness ? "Business · posts only" : "Person · book and post")
                        Button("Sign out", role: .destructive) { Task { await app.signOut(); dismiss() } }
                    }
                }
            }
            .font(Typeface.body)
            .navigationTitle("Settings")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Close") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) { Button("Save") { Task { await save() } }.disabled(saving) }
            }
            .onAppear { draft = app.profile; skills = app.profile?.skills.joined(separator: ", ") ?? "" }
        }
    }

    private func save() async {
        guard var p = draft, let service = app.service else { return }
        saving = true
        defer { saving = false }
        p.skills = skills.split(separator: ",").map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        func blankNil(_ s: String?) -> String? { (s?.isEmpty ?? true) ? nil : s }
        p.homeArea = blankNil(p.homeArea); p.city = blankNil(p.city); p.bio = blankNil(p.bio)
        do {
            try await service.updateProfile(p)
            await app.loadProfile()
            dismiss()
        } catch { app.handle(error) }
    }
}
