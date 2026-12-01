import SwiftUI

/// Posted detail: seat fill, then Applied / Confirmed / Suggested. Applicants are sorted by show-up rate,
/// with Confirm and Pass. Live via Realtime on `applications` (slot_id=eq.<id>).
/// After the start, confirmed people get `mark_attendance`.
struct PostedSlotScreen: View {
    let slot: PostedSlot
    var preloaded: [Applicant]?
    var preloadedStats: [UUID: ProfileStats] = [:]

    enum Tab: Hashable { case applied, confirmed, suggested }

    @Environment(AppModel.self) private var app
    @State private var applicants: [Applicant] = []
    @State private var stats: [UUID: ProfileStats] = [:]
    @State private var regulars: [SavedWorker] = []
    @State private var tab: Tab = .applied
    @State private var busyID: UUID?
    @State private var confirmCancel = false
    @State private var live = false

    private var started: Bool { slot.startsAt <= .now }
    private var waiting: [Applicant] { sorted(applicants.filter { $0.status == .applied || $0.status == .waitlisted }) }
    private var confirmed: [Applicant] { sorted(applicants.filter { [.confirmed, .completed, .noShow].contains($0.status) }) }
    private var suggested: [SavedWorker] { regulars.filter { r in !applicants.contains { $0.applicant.id == r.worker.id } } }
    private var seatsTaken: Int { applicants.filter { $0.status == .confirmed || $0.status == .completed }.count }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                header
                Segmented(options: [Tab.applied, .confirmed, .suggested], selection: $tab,
                          label: { ["Applied", "Confirmed", "Suggested"][[Tab.applied, .confirmed, .suggested].firstIndex(of: $0)!] },
                          badge: { t in t == .applied ? waiting.count : (t == .confirmed ? confirmed.count : suggested.count) },
                          accessibilityName: "Applicants")
                switch tab {
                case .applied:
                    if waiting.isEmpty { hint(slot.status == .draft ? "This is a draft. Publish it to get applicants." : "No one waiting. New applicants appear here live.") }
                    ForEach(waiting) { a in applicantRow(a) }
                case .confirmed:
                    if started && !confirmed.isEmpty {
                        Notice(icon: "checklist", text: "The slot has started. Mark who came and how you paid.")
                    }
                    if confirmed.isEmpty { hint("Nobody confirmed yet.") }
                    ForEach(confirmed) { a in applicantRow(a) }
                case .suggested:
                    if suggested.isEmpty { hint("People you save after a slot show up here, so you can offer them the next one first.") }
                    ForEach(suggested) { r in
                        PersonRow(person: r.worker, stats: stats[r.worker.id]) { Tag(text: "Regular", kind: .biz) }
                    }
                }
                if !started && slot.status != .cancelled {
                    Button("Cancel this slot", role: .destructive) { confirmCancel = true }
                        .font(Typeface.hind(15, .semibold)).foregroundStyle(SpareBirdsColor.bad).minTouchTarget().padding(.top, 8)
                }
            }
            .padding(20)
        }
        .background(SpareBirdsColor.ground.ignoresSafeArea())
        .navigationTitle("Posted slot")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
        .refreshable { await load() }
        .task {
            if let preloaded { applicants = preloaded; stats = preloadedStats; return }
            await load()
        }
        .task { await listen() }
        .confirmationDialog("Cancel this slot?", isPresented: $confirmCancel, titleVisibility: .visible) {
            Button("Cancel slot", role: .destructive) { Task { await cancel() } }
        } message: { Text("Everyone who applied is told it's cancelled.") }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .top, spacing: 12) {
                Board(text: Fmt.board(slot.startsAt, slot.endsAt), category: slot.category, style: .md,
                      spoken: Fmt.spokenRange(slot.startsAt, slot.endsAt))
                Spacer()
                if live { Tag(text: "Live", kind: .ok, icon: "dot.radiowaves.left.and.right") }
            }
            Text(slot.title).font(Typeface.hind(21, .bold, relativeTo: .title2)).foregroundStyle(SpareBirdsColor.ink)
            Text("\(Fmt.dayMonth(slot.startsAt)) · \(Fmt.rupees(slot.payPerPerson)) each · \(slot.isRemote ? "Remote" : (slot.areaText ?? ""))")
                .font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink2)
            HStack(spacing: 5) {
                ForEach(0..<slot.seats, id: \.self) { i in
                    RoundedRectangle(cornerRadius: 4).fill(i < seatsTaken ? SpareBirdsColor.board : SpareBirdsColor.line).frame(height: 10)
                }
            }
            .accessibilityElement().accessibilityLabel("\(seatsTaken) of \(slot.seats) seats filled")
            Text("\(seatsTaken) of \(slot.seats) seats filled").font(Typeface.hind(13, .semibold)).foregroundStyle(SpareBirdsColor.ink3)
                .accessibilityHidden(true)
        }
        .surfaceCard()
    }

    private func hint(_ text: String) -> some View {
        Text(text).font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink3).padding(.vertical, 8)
    }

    @ViewBuilder private func applicantRow(_ a: Applicant) -> some View {
        PersonRow(person: a.applicant, stats: stats[a.applicant.id]) {
            if busyID == a.id { ProgressView() }
            else {
                switch a.status {
                case .applied, .waitlisted:
                    VStack(spacing: 6) {
                        Button("Confirm") { act(a) { try await $0.confirmApplicant(a.id) } }.buttonStyle(.primarySmall)
                            .disabled(seatsTaken >= slot.seats)
                        Button("Pass") { act(a) { try await $0.declineApplicant(a.id) } }.buttonStyle(.ghostSmall)
                    }
                case .confirmed where started:
                    Menu {
                        Button("Came · paid by UPI") { act(a) { try await $0.markAttendance(a.id, attended: true, payment: .paidUPI) } }
                        Button("Came · paid in cash") { act(a) { try await $0.markAttendance(a.id, attended: true, payment: .paidCash) } }
                        Button("Came · not paid yet") { act(a) { try await $0.markAttendance(a.id, attended: true, payment: .unpaid) } }
                        Button("Didn't come", role: .destructive) { act(a) { try await $0.markAttendance(a.id, attended: false, payment: .unpaid) } }
                    } label: { Text("Mark").frame(minWidth: 60) }
                    .buttonStyle(.primarySmall)
                case .confirmed:
                    Tag(text: a.seatNo.map { "Seat \($0)" } ?? "Confirmed", kind: .ok, icon: "checkmark")
                case .completed:
                    VStack(alignment: .trailing, spacing: 4) {
                        Tag(text: a.paymentStatus == .unpaid ? "Came · unpaid" : "Came · paid", kind: .ok)
                        Button("Save") { Task { try? await app.service?.saveWorker(a.applicant.id); app.toast = .init(text: "Saved \(a.applicant.displayName) as a regular.") } }
                            .font(Typeface.hind(13, .semibold)).minTouchTarget()
                    }
                case .noShow: Tag(text: "Didn't come", kind: .bad)
                default: EmptyView()
                }
            }
        }
    }

    private func sorted(_ list: [Applicant]) -> [Applicant] {
        list.sorted { a, b in
            let ra = stats[a.applicant.id]?.showUpRate ?? -1, rb = stats[b.applicant.id]?.showUpRate ?? -1
            return ra != rb ? ra > rb : (a.createdAt ?? .distantPast) < (b.createdAt ?? .distantPast)
        }
    }

    private func act(_ a: Applicant, _ op: @escaping (any SpareBirdsService) async throws -> Void) {
        guard let service = app.service else { return }
        Task {
            busyID = a.id
            defer { busyID = nil }
            do { try await op(service); await load(); app.dataVersion += 1 }
            catch { app.handle(error) }
        }
    }

    private func load() async {
        guard let service = app.service else { return }
        do {
            applicants = try await service.applicants(slotID: slot.id)
            regulars = (try? await service.savedWorkers()) ?? []
            let ids = Set(applicants.map(\.applicant.id) + regulars.map(\.worker.id)).subtracting(stats.keys)
            await withTaskGroup(of: (UUID, ProfileStats?).self) { g in
                for id in ids { g.addTask { (id, try? await service.profileStats(id)) } }
                for await (id, s) in g { if let s { stats[id] = s } }
            }
        } catch { app.handle(error) }
    }

    private func listen() async {
        guard let service = app.service, preloaded == nil else { return }
        live = true
        for await _ in service.applicationChanges(slotID: slot.id) { await load() }
        live = false
    }

    private func cancel() async {
        do { try await app.service?.cancelSlot(slot.id); app.toast = .init(text: "Slot cancelled."); app.dataVersion += 1 }
        catch { app.handle(error) }
    }
}

/// A person with their show-up rate bar.
struct PersonRow<Trailing: View>: View {
    let person: ProfileBrief
    let stats: ProfileStats?
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 12) {
            Avatar(name: person.displayName, square: person.isBusiness, size: 40)
            VStack(alignment: .leading, spacing: 3) {
                HStack(spacing: 6) {
                    Text(person.displayName).font(Typeface.hind(15, .bold)).foregroundStyle(SpareBirdsColor.ink)
                    if person.idVerified { Image(systemName: "checkmark.shield.fill").font(.system(size: 12)).foregroundStyle(SpareBirdsColor.ok).accessibilityLabel("ID verified") }
                }
                if let s = stats, let rate = s.showUpRate {
                    HStack(spacing: 8) {
                        GeometryReader { g in
                            ZStack(alignment: .leading) {
                                Capsule().fill(SpareBirdsColor.line)
                                Capsule().fill(rate >= 90 ? SpareBirdsColor.ok : SpareBirdsColor.warn).frame(width: g.size.width * rate / 100)
                            }
                        }
                        .frame(width: 70, height: 6)
                        Text("\(Int(rate))%").font(Typeface.hind(13, .bold)).foregroundStyle(SpareBirdsColor.ink)
                    }
                    .accessibilityElement().accessibilityLabel("\(Int(rate)) percent show-up")
                    Text("\(s.slotsDone) done\(s.ratingAvg.map { " · ★ " + String(format: "%.1f", $0) } ?? "")")
                        .font(Typeface.hind(12.5)).foregroundStyle(SpareBirdsColor.ink3).lineLimit(1)
                } else {
                    Tag(text: "No history yet", kind: .muted)
                }
                if let area = person.homeArea { Text(area).font(Typeface.hind(12.5)).foregroundStyle(SpareBirdsColor.ink3) }
            }
            .accessibilityElement(children: .combine)
            Spacer(minLength: 0)
            trailing()
        }
        .padding(12)
        .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .cardShadow()
    }
}
