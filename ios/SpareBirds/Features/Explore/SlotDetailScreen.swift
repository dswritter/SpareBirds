import SwiftUI

/// Slot detail via `slot_details`. The exact address and report note appear only for insiders.
struct SlotDetailScreen: View {
    let slotID: UUID
    var summary: NearbySlot?

    @Environment(AppModel.self) private var app
    @State private var detail: SlotDetail?
    @State private var stats: ProfileStats?
    @State private var error: String?
    @State private var busy = false
    @State private var confirmWithdraw = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                if let d = detail { content(d) }
                else if let error { EmptyState(icon: "exclamationmark.triangle", title: "Couldn't open this slot", message: error) }
                else { ProgressView().frame(maxWidth: .infinity, minHeight: 200) }
            }
            .padding(20)
        }
        .background(SpareBirdsColor.ground.ignoresSafeArea())
        .navigationTitle("Slot")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
        .safeAreaInset(edge: .bottom) { if let d = detail { bottomBar(d) } }
        .task(id: app.dataVersion) { await load() }
        .confirmationDialog("Cancel your booking?", isPresented: $confirmWithdraw, titleVisibility: .visible) {
            Button("Cancel booking", role: .destructive) { Task { await withdraw() } }
        } message: {
            Text("Cancelling a confirmed seat within 18 hours of the start counts as a late cancel and lowers your show-up rate.")
        }
    }

    @ViewBuilder private func content(_ d: SlotDetail) -> some View {
        Board(text: Fmt.board(d.startsAt, d.endsAt), category: d.category, style: .lg, spoken: Fmt.spokenRange(d.startsAt, d.endsAt))
        Text(d.title).font(Typeface.title).foregroundStyle(SpareBirdsColor.ink).accessibilityAddTraits(.isHeader)
        HStack(spacing: 14) {
            Label(d.isRemote ? "Remote" : (d.areaText ?? d.city ?? ""), systemImage: d.isRemote ? "globe" : "mappin.and.ellipse")
            Label("\(Fmt.rupees(d.payPerPerson)) each", systemImage: "indianrupeesign")
            Label(d.policy.label, systemImage: "person.badge.shield.checkmark")
        }
        .labelStyle(TightLabel(spacing: 5))
        .font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink2)
        .lineLimit(1).minimumScaleFactor(0.8)

        seatFill(d)

        if let me = d.myApplication { statusCard(me) }

        let addr = d.addressText ?? ""
        if !addr.isEmpty || d.reportNote != nil {
            VStack(alignment: .leading, spacing: 6) {
                SectionLabel(text: "Where to report")
                if !addr.isEmpty { Text(addr).font(Typeface.hind(15, .semibold)) }
                if let note = d.reportNote { Text(note).font(Typeface.hind(14.5)).foregroundStyle(SpareBirdsColor.ink2) }
            }
            .surfaceCard()
        } else if !d.isRemote {
            Label("The exact address is shared once you're confirmed.", systemImage: "lock")
                .font(Typeface.hind(13.5)).foregroundStyle(SpareBirdsColor.ink3).labelStyle(TightLabel(spacing: 6))
        }

        if let desc = d.description, !desc.isEmpty {
            VStack(alignment: .leading, spacing: 6) {
                SectionLabel(text: "About the slot")
                Text(desc).font(Typeface.body).foregroundStyle(SpareBirdsColor.ink)
            }
            .surfaceCard()
        }

        if let p = d.poster {
            HStack(spacing: 12) {
                Avatar(name: p.displayName, square: p.isBusiness, size: 40)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(p.displayName).font(Typeface.hind(15.5, .bold))
                        if p.isBusiness { Tag(text: "Business", kind: .biz) }
                        if p.idVerified == true { Verified() }
                    }
                    if let s = stats {
                        Text(posterLine(s)).font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
                    }
                }
                Spacer()
            }
            .surfaceCard()
            .accessibilityElement(children: .combine)
        }
    }

    private func posterLine(_ s: ProfileStats) -> String {
        var parts = ["\(s.slotsPosted) slots posted"]
        if let r = s.ratingAvg { parts.append("★ \(String(format: "%.1f", r))") }
        return parts.joined(separator: " · ")
    }

    private func seatFill(_ d: SlotDetail) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("\(d.seatsTaken) of \(d.seats) seats filled").font(Typeface.hind(14.5, .semibold))
                Spacer()
                Text(d.bookingMode == .instant ? "Instant booking" : "Poster confirms").font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
            }
            GeometryReader { g in
                ZStack(alignment: .leading) {
                    Capsule().fill(SpareBirdsColor.line)
                    Capsule().fill(SpareBirdsColor.board).frame(width: g.size.width * CGFloat(d.seatsTaken) / CGFloat(max(d.seats, 1)))
                }
            }
            .frame(height: 6)
        }
        .surfaceCard()
        .accessibilityElement(children: .combine)
    }

    private func statusCard(_ a: ApplicationRow) -> some View {
        let (text, kind): (String, Tag.Kind) = switch a.status {
        case .confirmed: ("You're booked\(a.seatNo.map { ", seat \($0)" } ?? "")", .ok)
        case .applied: ("Applied, waiting for the poster", .warn)
        case .waitlisted: ("On the waitlist\(a.waitlistPos.map { ", #\($0)" } ?? "")", .warn)
        case .completed: ("Completed", .ok)
        case .declined: ("Not picked this time", .muted)
        case .withdrawn, .lateCancel: ("You cancelled", .muted)
        case .noShow: ("Marked as missed", .bad)
        }
        return HStack { Tag(text: text, kind: kind, icon: kind == .ok ? "checkmark" : nil); Spacer() }
    }

    @ViewBuilder private func bottomBar(_ d: SlotDetail) -> some View {
        HStack(spacing: 10) {
            if d.isMine {
                Text("This is your slot. Manage it in My slots.").font(Typeface.hind(14, .medium)).foregroundStyle(SpareBirdsColor.ink2)
                Spacer()
                Button("Open") { app.tab = .mySlots }.buttonStyle(.primarySmall)
            } else if app.isBusiness {
                Text("Business accounts can't book slots").font(Typeface.hind(14.5, .semibold)).foregroundStyle(SpareBirdsColor.ink3)
                    .frame(maxWidth: .infinity, minHeight: 50)
            } else if let a = d.myApplication, a.status.isActive {
                Button("Cancel booking") { confirmWithdraw = true }.buttonStyle(SlotButtonStyle(kind: .ghost, fullWidth: true, height: 50))
            } else {
                Button {
                    app.toggleSave(d.id)
                } label: {
                    Image(systemName: app.isSaved(d.id) ? "bookmark.fill" : "bookmark").frame(width: 50, height: 50)
                }
                .buttonStyle(.ghost)
                .accessibilityLabel(app.isSaved(d.id) ? "Saved" : "Save")
                Button {
                    Task { busy = true; await app.book(SlotContext(d)); busy = false }
                } label: {
                    if busy { ProgressView().tint(.white) }
                    else { Text(d.status == .full ? "Join waitlist · \(Fmt.rupees(d.payPerPerson))"
                                : "\(d.bookingMode == .instant ? "Book slot" : "Apply") · \(Fmt.rupees(d.payPerPerson))") }
                }
                .buttonStyle(.primaryFull)
                .disabled(d.status == .locked || d.status == .completed || d.status == .cancelled)
            }
        }
        .padding(.horizontal, 20).padding(.vertical, 10)
        .background(.bar)
    }

    private func load() async {
        guard let service = app.service else { error = AppError.notConfigured.message; return }
        do {
            let d = try await service.slotDetails(slotID)
            detail = d
            stats = try? await service.profileStats(d.posterId)
        } catch {
            self.error = AppError.from(error).message
        }
    }

    private func withdraw() async {
        guard let service = app.service, let a = detail?.myApplication else { return }
        do {
            let r = try await service.withdraw(applicationID: a.id)
            app.toast = .init(text: r.status == .lateCancel ? "Cancelled. This counts as a late cancel." : "Booking cancelled.")
            app.dataVersion += 1
        } catch { app.handle(error) }
    }
}
