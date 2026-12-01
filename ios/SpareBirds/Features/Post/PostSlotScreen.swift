import CoreLocation
import SwiftUI

/// Screen 5: post a slot through `create_slot`. People and businesses can both post.
struct PostSlotScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var draft: NewSlotDraft
    @State private var day: Date
    @State private var busy = false
    @State private var error: String?
    @State private var locating = false

    init() {
        // Default: next Saturday 10 AM–2 PM IST.
        let cal = Fmt.calendar
        let (sat, _) = Fmt.weekendBounds()
        var start = cal.date(bySettingHour: 10, minute: 0, second: 0, of: sat) ?? sat
        if start < .now.addingTimeInterval(3600) { start = cal.date(byAdding: .day, value: 7, to: start) ?? start }
        let end = start.addingTimeInterval(4 * 3600)
        _draft = State(initialValue: NewSlotDraft(startsAt: start, endsAt: end))
        _day = State(initialValue: start)
    }

    private var titleOK: Bool { draft.title.trimmingCharacters(in: .whitespaces).count >= 4 }
    private var timeOK: Bool { draft.endsAt > draft.startsAt && draft.endsAt.timeIntervalSince(draft.startsAt) <= 16 * 3600 }
    private var placeOK: Bool { draft.isRemote || !draft.areaText.trimmingCharacters(in: .whitespaces).isEmpty || draft.lat != nil }
    private var canPost: Bool { titleOK && timeOK && placeOK && !busy }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if !app.isConfigured { BackendNotConfigured() }
                    field("What do you need done?") {
                        TextField("e.g. Help me run a stall at the flea market", text: $draft.title).inputBox()
                    }
                    field("Kind of work") {
                        FlowChips(items: SlotCategory.allCases) { c in
                            Chip(title: c.shortLabel, dot: c.fill, selected: draft.category == c) {
                                draft.category = c
                                draft.isRemote = c == .remote
                            }
                        }
                    }
                    timeRow
                    HStack(alignment: .top, spacing: 10) {
                        field("People") { stepper }
                        field("Pay each") {
                            HStack(spacing: 2) {
                                Text("₹").font(Typeface.body).foregroundStyle(SpareBirdsColor.ink2)
                                TextField("600", value: $draft.payPerPerson, format: .number).keyboardType(.numberPad)
                                    .accessibilityLabel("Pay each, rupees")
                            }
                            .inputBox()
                        }
                    }
                    field("Who can book") {
                        Segmented(options: BookingPolicy.allCases, selection: $draft.policy, label: \.shortLabel, accessibilityName: "Who can book")
                    }
                    place
                    field("How people join") {
                        Segmented(options: [BookingMode.instant, .approve], selection: $draft.bookingMode,
                                  label: { $0 == .instant ? "Instant booking" : "I'll confirm" }, accessibilityName: "How people join")
                    }
                    field("Details (optional)") {
                        TextField("What to wear, what to bring, what you'll pay for", text: $draft.description, axis: .vertical)
                            .lineLimit(3...6).padding(.vertical, 10).inputBox()
                    }
                    preview
                    if let error {
                        Label(error, systemImage: "exclamationmark.circle").font(Typeface.hind(14, .medium))
                            .foregroundStyle(SpareBirdsColor.bad).labelStyle(TightLabel(spacing: 6))
                    }
                }
                .padding(.horizontal, 20).padding(.vertical, 12)
            }
            .scrollDismissesKeyboard(.interactively)
            .background(SpareBirdsColor.ground.ignoresSafeArea())
            .safeAreaInset(edge: .bottom) {
                Button { Task { await submit(publish: true) } } label: {
                    if busy { ProgressView().tint(SpareBirdsColor.yellowInk) } else { Text("Post slot") }
                }
                .buttonStyle(.yellowFull)
                .disabled(!canPost)
                .opacity(canPost || busy ? 1 : 0.6)
                .padding(.horizontal, 20).padding(.top, 10).padding(.bottom, 8)
                .background(SpareBirdsColor.ground)
            }
            .navigationTitle("Post a slot")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button { dismiss() } label: { Image(systemName: "xmark") }.accessibilityLabel("Close")
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Save draft") { Task { await submit(publish: false) } }.disabled(!titleOK || !timeOK || busy)
                }
            }
        }
        .tint(SpareBirdsColor.board)
    }

    // MARK: Pieces

    private func field<C: View>(_ label: String, @ViewBuilder _ content: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 6) { FieldLabel(text: label); content() }
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var timeRow: some View {
        HStack(alignment: .top, spacing: 8) {
            field("Date") {
                DatePicker("Date", selection: $day, in: Date.now..., displayedComponents: .date)
                    .labelsHidden().frame(maxWidth: .infinity, alignment: .leading)
            }
            field("From") {
                DatePicker("From", selection: $draft.startsAt, displayedComponents: .hourAndMinute).labelsHidden()
            }
            field("To") {
                DatePicker("To", selection: $draft.endsAt, displayedComponents: .hourAndMinute).labelsHidden()
            }
        }
        .environment(\.timeZone, Fmt.ist)
        .onChange(of: day) { _, d in moveTimes(to: d) }
        .onChange(of: draft.startsAt) { _, _ in moveTimes(to: day) }
    }

    /// Keeps start and end on the chosen IST day; an end before the start rolls to the next morning.
    private func moveTimes(to d: Date) {
        let cal = Fmt.calendar
        func onDay(_ t: Date) -> Date {
            let hm = cal.dateComponents([.hour, .minute], from: t)
            return cal.date(bySettingHour: hm.hour ?? 0, minute: hm.minute ?? 0, second: 0, of: d) ?? t
        }
        let s = onDay(draft.startsAt)
        var e = onDay(draft.endsAt)
        if e <= s { e = cal.date(byAdding: .day, value: 1, to: e) ?? e }
        if s != draft.startsAt { draft.startsAt = s }
        if e != draft.endsAt { draft.endsAt = e }
    }

    private var stepper: some View {
        HStack(spacing: 0) {
            Button { draft.seats = max(1, draft.seats - 1) } label: { Text("−").font(.system(size: 22)).frame(width: 44, height: 46) }
                .accessibilityLabel("Fewer people")
            Text("\(draft.seats)").font(Typeface.hind(17, .bold)).frame(minWidth: 30)
                .accessibilityLabel("\(draft.seats) people")
            Button { draft.seats = min(200, draft.seats + 1) } label: { Text("+").font(.system(size: 22)).frame(width: 44, height: 46) }
                .accessibilityLabel("More people")
        }
        .foregroundStyle(SpareBirdsColor.board)
        .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 10))
        .overlay(RoundedRectangle(cornerRadius: 10).strokeBorder(SpareBirdsColor.line2))
    }

    @ViewBuilder private var place: some View {
        field("Where") {
            Toggle(isOn: $draft.isRemote) { Text("Remote, done from home").font(Typeface.hind(15, .medium)) }
                .tint(SpareBirdsColor.board)
            if !draft.isRemote {
                TextField("Area, e.g. Jyoti Nivas grounds, Koramangala", text: $draft.areaText).inputBox()
                TextField("Street address (only confirmed people see it)", text: $draft.addressText).inputBox()
                TextField("Where to report (optional, private)", text: $draft.reportNote).inputBox()
                HStack {
                    Button {
                        Task { await useCurrentLocation() }
                    } label: {
                        Label(draft.lat == nil ? "Pin my current location" : "Pinned to your location", systemImage: draft.lat == nil ? "location" : "checkmark.circle.fill")
                            .font(Typeface.hind(14, .semibold))
                    }
                    .minTouchTarget()
                    if locating { ProgressView() }
                    Spacer()
                }
                Text("Without a pin we place it from the area and address you type.")
                    .font(Typeface.caption).foregroundStyle(SpareBirdsColor.ink3)
            }
        }
    }

    private var preview: some View {
        HStack(spacing: 12) {
            Board(text: Fmt.board(draft.startsAt, draft.endsAt), category: draft.category)
            VStack(alignment: .leading, spacing: 1) {
                Text(draft.title.isEmpty ? "Your slot title" : draft.title).font(Typeface.hind(14, .bold)).lineLimit(1)
                Text("\(Fmt.rupees(draft.payPerPerson)) · \(draft.seats) spot\(draft.seats == 1 ? "" : "s") · \(draft.isRemote ? "remote" : (draft.areaText.isEmpty ? "add an area" : draft.areaText))")
                    .font(Typeface.hind(12.5)).foregroundStyle(SpareBirdsColor.ink3).lineLimit(1)
            }
            Spacer(minLength: 0)
        }
        .padding(12)
        .background(Palette.soft, in: RoundedRectangle(cornerRadius: 12))
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Preview: \(draft.title), \(Fmt.spokenRange(draft.startsAt, draft.endsAt))")
    }

    // MARK: Actions

    private func useCurrentLocation() async {
        if app.location.isUndetermined { app.location.requestPermission() }
        locating = true
        defer { locating = false }
        if let loc = await app.location.current() {
            draft.lat = loc.coordinate.latitude
            draft.lng = loc.coordinate.longitude
        } else {
            error = "We couldn't get your location. Type the area and address instead."
        }
    }

    private func geocode() async -> CLLocationCoordinate2D? {
        let q = [draft.addressText, draft.areaText, draft.city].filter { !$0.isEmpty }.joined(separator: ", ")
        let marks = try? await CLGeocoder().geocodeAddressString(q)
        return marks?.first?.location?.coordinate
    }

    private func submit(publish: Bool) async {
        guard let service = app.service else { error = AppError.notConfigured.message; return }
        guard app.requireSignIn(for: .post) else { return }
        busy = true; error = nil
        defer { busy = false }
        if !draft.isRemote, draft.lat == nil, let c = await geocode() {
            draft.lat = c.latitude; draft.lng = c.longitude
        }
        if !draft.isRemote, draft.lat == nil {
            error = ServerCode.locationRequired.copy
            return
        }
        do {
            _ = try await service.createSlot(draft, publish: publish)
            app.toast = .init(text: publish ? "Posted. We'll tell you as people book." : "Saved as a draft.")
            app.dataVersion += 1
            app.tab = .mySlots
            dismiss()
        } catch {
            let e = AppError.from(error)
            if e.isAuthRequired { app.handle(error, retry: .post); dismiss() } else { self.error = e.message }
        }
    }
}

/// Wrapping chips.
struct FlowChips<Item: Identifiable, Content: View>: View {
    let items: [Item]
    @ViewBuilder let content: (Item) -> Content
    var body: some View {
        FlowLayout(spacing: 8) { ForEach(items) { content($0) } }
    }
}

struct FlowLayout: Layout {
    var spacing: CGFloat = 8
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width ?? .infinity
        var x: CGFloat = 0, y: CGFloat = 0, row: CGFloat = 0, maxX: CGFloat = 0
        for s in subviews {
            let sz = s.sizeThatFits(.unspecified)
            if x > 0, x + sz.width > width { x = 0; y += row + spacing; row = 0 }
            x += sz.width + spacing; row = max(row, sz.height); maxX = max(maxX, x - spacing)
        }
        return CGSize(width: min(maxX, width), height: y + row)
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, row: CGFloat = 0
        for s in subviews {
            let sz = s.sizeThatFits(.unspecified)
            if x > bounds.minX, x + sz.width > bounds.maxX { x = bounds.minX; y += row + spacing; row = 0 }
            s.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(sz))
            x += sz.width + spacing; row = max(row, sz.height)
        }
    }
}
