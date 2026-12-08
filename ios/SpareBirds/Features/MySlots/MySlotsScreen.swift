import SwiftUI

enum MySlotsView: Hashable { case applied, posted }

@MainActor @Observable
final class MySlotsModel {
    var counts: SlotCounts?
    var applied: [MyApplication] = []
    var posted: [PostedSlot] = []
    var saved: [SlotDetail] = []
    var view: MySlotsView = .applied
    var loading = false
    var error: String?
    var unread = 0

    func load(app: AppModel) async {
        guard let service = app.service, app.isSignedIn else { return }
        loading = true; error = nil
        defer { loading = false }
        do {
            async let c = service.mySlotCounts()
            async let a = service.myApplications()
            async let p = service.myPostedSlots()
            let (cc, aa, pp) = try await (c, a, p)
            counts = cc; applied = aa; posted = pp
            if cc.isBusiness == true || app.isBusiness { view = .posted }
            else if aa.isEmpty && !pp.isEmpty { view = .posted }
            unread = (try? await service.unreadNotificationCount()) ?? 0
            var s: [SlotDetail] = []
            for id in app.savedSlotIDs.prefix(10) { if let d = try? await service.slotDetails(id) { s.append(d) } }
            saved = s.sorted { $0.startsAt < $1.startsAt }
        } catch {
            self.error = AppError.from(error).message
        }
    }

    var showsToggle: Bool { counts?.showsToggle ?? false }
}

/// Screen 6: My nest, Going ↔ Hosting. The toggle shows only when `my_slot_counts()` has both; never for businesses.
struct MySlotsScreen: View {
    @Environment(AppModel.self) private var app
    @State private var model = MySlotsModel()
    @State private var path = NavigationPath()
    var preloaded: MySlotsModel?

    var body: some View {
        NavigationStack(path: $path) {
            VStack(spacing: 0) {
                HStack {
                    Text("My nest").font(Typeface.hind(22, .bold, relativeTo: .title2)).foregroundStyle(SpareBirdsColor.ink)
                        .accessibilityAddTraits(.isHeader)
                    Spacer()
                    Image(systemName: m.unread > 0 ? "bell.badge" : "bell").font(.system(size: 20))
                        .foregroundStyle(SpareBirdsColor.ink2)
                        .accessibilityLabel(m.unread > 0 ? "\(m.unread) unread notifications" : "No new notifications")
                }
                .padding(.horizontal, 20).padding(.top, 6).padding(.bottom, 12)
                content
            }
            .background(SpareBirdsColor.ground.ignoresSafeArea())
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: PostedSlot.self) { PostedSlotScreen(slot: $0) }
            .navigationDestination(for: UUID.self) { SlotDetailScreen(slotID: $0) }
        }
        .task(id: "\(app.dataVersion)-\(app.isSignedIn)") {
            if preloaded == nil { await model.load(app: app) }
            #if DEBUG
            if UserDefaults.standard.string(forKey: "demo") == "posted", path.isEmpty, let first = model.posted.first { path.append(first) }
            #endif
        }
    }

    private var m: MySlotsModel { preloaded ?? model }

    @ViewBuilder private var content: some View {
        if !app.isConfigured && preloaded == nil {
            VStack { BackendNotConfigured(); Spacer() }.padding(.horizontal, 20)
        } else if !app.isSignedIn && preloaded == nil {
            EmptyState(icon: "calendar", title: "Your nest lives here",
                       message: "Sign in to see the slots you're going to and the ones you're hosting.",
                       actionTitle: "Sign in") { app.gate = GateRequest(action: .viewMine) }
            Spacer()
        } else {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 10) {
                    if m.showsToggle {
                        Segmented(options: [MySlotsView.applied, .posted], selection: Binding(get: { m.view }, set: { m.view = $0 }),
                                  label: { $0 == .applied ? "Going" : "Hosting" },
                                  badge: { $0 == .applied ? m.counts?.appliedUpcoming : m.counts?.postedUpcoming },
                                  accessibilityName: "View")
                            .padding(.top, 4).padding(.bottom, 2)
                    }
                    if let e = m.error { Notice(icon: "exclamationmark.triangle", text: e, info: false) }
                    if m.view == .applied && !app.isBusiness { appliedList } else { postedList }
                }
                .padding(.horizontal, 20).padding(.bottom, 20)
            }
            .refreshable { await model.load(app: app) }
        }
    }

    // MARK: Going

    @ViewBuilder private var appliedList: some View {
        if let n = m.counts?.newApplicants, n > 0 {
            Notice(icon: "person.2", text: "\(n) new applicant\(n == 1 ? "" : "s") on slots you're hosting.", actionTitle: "Review") {
                m.view = .posted
            }
            .padding(.bottom, 2)
        }
        if m.applied.isEmpty && m.saved.isEmpty && !m.loading {
            EmptyState(icon: "calendar.badge.plus", title: "Nothing booked yet", message: "Book a slot from Explore and it shows up here.",
                       actionTitle: "Explore slots") { app.tab = .explore }
        }
        let groups = Dictionary(grouping: m.applied) { Fmt.section(for: $0.slot.startsAt) }
        ForEach(Self.order.filter { groups[$0] != nil }, id: \.self) { section in
            SectionLabel(text: section).padding(.top, 8)
            ForEach(groups[section]!.sorted { $0.slot.startsAt < $1.slot.startsAt }) { a in
                NavigationLink(value: a.slot.id) { AppliedRow(item: a) }.buttonStyle(.plain)
            }
        }
        if !m.saved.isEmpty {
            SectionLabel(text: "Saved").padding(.top, 8)
            ForEach(m.saved) { d in
                NavigationLink(value: d.id) {
                    SlotRow(start: d.startsAt, end: d.endsAt, category: d.category, title: d.title,
                            subtitle: "\(d.poster?.displayName ?? "") · \(Fmt.rupees(d.payPerPerson))") {
                        Tag(text: "Saved", kind: .biz, icon: "bookmark.fill")
                    }
                }.buttonStyle(.plain)
            }
        }
    }

    static let order = ["This weekend", "This week", "Next week", "Later", "Earlier"]

    // MARK: Hosting

    @ViewBuilder private var postedList: some View {
        if m.showsToggle, let n = m.counts?.appliedUpcoming, n > 0 {
            Notice(icon: "calendar", text: "You're going to \(n) upcoming slot\(n == 1 ? "" : "s").", actionTitle: "See them") { m.view = .applied }
        }
        if m.posted.isEmpty && !m.loading {
            EmptyState(icon: "plus.square", title: "Not hosting anything yet", message: "Need someone for a few hours? Post a slot.",
                       actionTitle: "Post a slot") { app.openPost() }
        }
        let groups = Dictionary(grouping: m.posted) { Fmt.section(for: $0.startsAt) }
        ForEach(Self.order.filter { groups[$0] != nil }, id: \.self) { section in
            SectionLabel(text: section).padding(.top, 8)
            ForEach(groups[section]!) { s in
                NavigationLink(value: s) {
                    SlotRow(start: s.startsAt, end: s.endsAt, category: s.category, title: s.title,
                            subtitle: "\(Fmt.rupees(s.payPerPerson)) each · \(s.confirmed) of \(s.seats) filled") {
                        if s.status == .draft { Tag(text: "Draft", kind: .muted) }
                        else if s.waiting > 0 { Tag(text: "\(s.waiting) new", kind: .warn) }
                        else if s.confirmed >= s.seats { Tag(text: "Full", kind: .ok, icon: "checkmark") }
                        else { Tag(text: "Open", kind: .biz) }
                    }
                }.buttonStyle(.plain)
            }
        }
    }
}

struct AppliedRow: View {
    let item: MyApplication
    var body: some View {
        let s = item.slot
        let past = s.status == .completed || s.status == .cancelled || item.status == .declined
        SlotRow(start: s.startsAt, end: s.endsAt, category: s.category, title: s.title,
                subtitle: [s.poster?.displayName, item.status == .declined ? "filled" : Fmt.rupees(s.payPerPerson), s.isRemote ? "remote" : nil]
                    .compactMap { $0 }.joined(separator: " · ")) {
            switch item.status {
            case .confirmed: Tag(text: "Booked", kind: .ok, icon: "checkmark")
            case .applied: Tag(text: "Waiting", kind: .warn)
            case .waitlisted: Tag(text: "Waitlist", kind: .warn)
            case .completed: Tag(text: item.paymentStatus == .unpaid ? "Done · unpaid" : "Done", kind: .ok)
            case .declined: Tag(text: "Not picked", kind: .muted)
            case .withdrawn, .lateCancel: Tag(text: "Cancelled", kind: .muted)
            case .noShow: Tag(text: "Missed", kind: .bad)
            }
        }
        .opacity(past ? 0.6 : 1)
    }
}

/// Mockup `.m-slot`.
struct SlotRow<Trailing: View>: View {
    let start: Date
    let end: Date
    let category: SlotCategory
    let title: String
    let subtitle: String
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                Text(Fmt.dayDate(start).uppercased()).font(Typeface.hind(11.5, .bold, relativeTo: .caption2)).tracking(0.4)
                    .foregroundStyle(SpareBirdsColor.ink3)
                Board(text: Fmt.range(start, end, compact: true), category: category, style: .sm)
            }
            .frame(width: 112, alignment: .leading)
            VStack(alignment: .leading, spacing: 1) {
                Text(title).font(Typeface.hind(15, .bold)).foregroundStyle(SpareBirdsColor.ink).lineLimit(2)
                Text(subtitle).font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3).lineLimit(1)
            }
            Spacer(minLength: 0)
            trailing()
        }
        .padding(12)
        .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .cardShadow()
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(title), \(Fmt.spokenRange(start, end)), \(subtitle)")
    }
}
