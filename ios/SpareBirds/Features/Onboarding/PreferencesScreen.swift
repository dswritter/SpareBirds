import SwiftUI

/// Screen 2: where and when to look. Two pages (step 2 and 3 of first run), skippable.
/// Also opened from Profile → Preferences / Availability, where it saves and closes.
struct PreferencesScreen: View {
    var onboarding = true
    var startPage = 0
    var onDone: (() -> Void)?

    @Environment(AppModel.self) private var model
    @State private var prefs = Preferences.default
    @State private var grid = AvailabilityGrid()
    @State private var page = 0
    @State private var saving = false
    @State private var cityText = ""

    var body: some View {
        VStack(spacing: 0) {
            header.padding(.horizontal, 20).padding(.top, 8)
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    if page == 0 { whereAndWhen } else { workTypes }
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 20)
            }
            footer
        }
        .background(SpareBirdsColor.ground.ignoresSafeArea())
        .onAppear {
            prefs = model.preferences
            grid = AvailabilityGrid(prefs.availability)
            cityText = prefs.city ?? model.profileCity
            page = startPage
        }
    }

    // MARK: Header

    private var header: some View {
        VStack(spacing: 10) {
            HStack {
                Button {
                    if page > 0 { withAnimation { page -= 1 } }
                    else if onboarding { model.phase = .welcome }
                    else { onDone?() }
                } label: {
                    Image(systemName: "chevron.left").font(.system(size: 19, weight: .semibold)).foregroundStyle(SpareBirdsColor.ink)
                        .minTouchTarget()
                }
                .accessibilityLabel(page > 0 ? "Back" : (onboarding ? "Back to sign in" : "Close"))
                Spacer()
                Text(onboarding ? "Step \(page + 2) of 3" : (page == 0 ? "Where and when" : "Work types"))
                    .font(Typeface.hind(14, .semibold)).foregroundStyle(SpareBirdsColor.ink3)
                Spacer()
                Button { skip() } label: { LinkText(text: onboarding ? "Skip" : "Cancel").font(Typeface.hind(14, .semibold)) }
                    .minTouchTarget()
            }
            if onboarding {
                HStack(spacing: 6) {
                    ForEach(0..<3) { i in
                        Capsule().fill(i <= page + 1 ? SpareBirdsColor.board : Palette.progressOff).frame(height: 5)
                    }
                }
                .accessibilityElement().accessibilityLabel("Step \(page + 2) of 3")
                .padding(.bottom, 8)
            }
        }
    }

    // MARK: Page 1

    @ViewBuilder private var whereAndWhen: some View {
        Text("Where and when should we look?")
            .font(Typeface.title).tracking(-0.4).foregroundStyle(SpareBirdsColor.ink)
            .padding(.top, 6).padding(.bottom, 6)
            .accessibilityAddTraits(.isHeader)
        Text("This tunes Explore. Posting a slot works anywhere.")
            .font(Typeface.hind(15)).foregroundStyle(SpareBirdsColor.ink2)

        question("How far will you travel?")
        Segmented(options: ExploreScope.allCases, selection: $prefs.scope, label: \.label, accessibilityName: "Distance")
        if prefs.scope == .nearby {
            HStack(alignment: .firstTextBaseline) {
                (Text("Within ") + Text("\(prefs.radiusKm) km").font(Typeface.hind(20, .bold, relativeTo: .title3)))
                    .font(Typeface.hind(16, .semibold))
                Spacer()
                Text("of \(model.profile?.homeArea ?? "you")").font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
            }
            .padding(.top, 14)
            Slider(value: Binding(get: { Double(prefs.radiusKm) }, set: { prefs.radiusKm = Int($0.rounded()) }),
                   in: 1...20, step: 1)
                .tint(SpareBirdsColor.board)
                .accessibilityLabel("Distance")
                .accessibilityValue("\(prefs.radiusKm) kilometres")
            HStack { Text("1 km"); Spacer(); Text("10"); Spacer(); Text("20 km") }
                .font(Typeface.hind(12)).foregroundStyle(SpareBirdsColor.ink3).accessibilityHidden(true)
        } else if prefs.scope == .city {
            VStack(alignment: .leading, spacing: 6) {
                FieldLabel(text: "City")
                TextField(model.profileCity, text: $cityText)
                    .textContentType(.addressCity)
                    .autocorrectionDisabled()
                    .inputBox()
                    .accessibilityLabel("City")
            }
            .padding(.top, 14)
        } else {
            Text("Only remote slots you can do from home.")
                .font(Typeface.hind(14)).foregroundStyle(SpareBirdsColor.ink3).padding(.top, 10)
        }
        if prefs.scope != .remote {
            HStack(spacing: 12) {
                Toggle("", isOn: $prefs.includeRemote).labelsHidden().tint(SpareBirdsColor.ok)
                    .accessibilityLabel("Also show remote work")
                VStack(alignment: .leading, spacing: 1) {
                    Text("Also show remote work").font(Typeface.hind(15, .bold)).foregroundStyle(SpareBirdsColor.ink)
                    Text("Work-from-home slots mixed into your feed.")
                        .font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
                }
                .accessibilityHidden(true)
                Spacer(minLength: 0)
            }
            .surfaceCard(radius: SpareBirdsRadius.card)
            .padding(.top, 14)
        }

        question("When are you usually free?")
        AvailabilityGridView(grid: $grid)

        HStack(spacing: 12) {
            Toggle("", isOn: $prefs.womenSafeFirst).labelsHidden().tint(SpareBirdsColor.ok)
                .accessibilityLabel("Prefer women-safe gigs")
            VStack(alignment: .leading, spacing: 1) {
                Text("Prefer women-safe gigs").font(Typeface.hind(15, .bold)).foregroundStyle(SpareBirdsColor.ink)
                Text("Verified posters, public venues and women-only slots first.")
                    .font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
            }
            .accessibilityHidden(true)
            Spacer(minLength: 0)
        }
        .surfaceCard(radius: SpareBirdsRadius.card)
        .padding(.top, 14)
    }

    // MARK: Page 2

    @ViewBuilder private var workTypes: some View {
        Text("What kind of work?")
            .font(Typeface.title).tracking(-0.4).foregroundStyle(SpareBirdsColor.ink)
            .padding(.top, 6).padding(.bottom, 6)
            .accessibilityAddTraits(.isHeader)
        Text("Pick any. You'll still see a slot someone shares with you.")
            .font(Typeface.hind(15)).foregroundStyle(SpareBirdsColor.ink2)

        question("Work types")
        VStack(spacing: 10) {
            ForEach(SlotCategory.allCases) { c in
                let on = prefs.categories.contains(c)
                Button {
                    if on { if prefs.categories.count > 1 { prefs.categories.removeAll { $0 == c } } }
                    else { prefs.categories.append(c) }
                } label: {
                    HStack(spacing: 12) {
                        Board(text: c.shortLabel.uppercased(), category: c, style: .sm).accessibilityHidden(true)
                        Text(c.label).font(Typeface.hind(16, .semibold)).foregroundStyle(SpareBirdsColor.ink)
                        Spacer()
                        Image(systemName: on ? "checkmark.circle.fill" : "circle")
                            .font(.system(size: 22)).foregroundStyle(on ? SpareBirdsColor.board : SpareBirdsColor.line2)
                    }
                    .padding(12)
                    .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(on ? SpareBirdsColor.board : SpareBirdsColor.line, lineWidth: on ? 2 : 1))
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(c.label)
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }

        question("Minimum pay per slot")
        HStack(alignment: .firstTextBaseline) {
            Text(prefs.minPay == 0 ? "Any pay" : "At least \(Fmt.rupees(prefs.minPay))")
                .font(Typeface.hind(18, .bold)).foregroundStyle(SpareBirdsColor.ink)
            Spacer()
        }
        Slider(value: Binding(get: { Double(prefs.minPay) }, set: { prefs.minPay = Int($0 / 100) * 100 }), in: 0...3000, step: 100)
            .tint(SpareBirdsColor.board)
            .accessibilityLabel("Minimum pay")
            .accessibilityValue(prefs.minPay == 0 ? "Any pay" : Fmt.rupees(prefs.minPay))
        HStack { Text("Any"); Spacer(); Text(Fmt.rupees(1500)); Spacer(); Text(Fmt.rupees(3000)) }
            .font(Typeface.hind(12)).foregroundStyle(SpareBirdsColor.ink3).accessibilityHidden(true)
    }

    // MARK: Footer

    private var footer: some View {
        Button {
            if page == 0 { withAnimation { page = 1 } } else { Task { await save() } }
        } label: {
            if saving { ProgressView().tint(.white) }
            else { Text(page == 0 ? "Continue · pick work types" : (onboarding ? "Start exploring" : "Save preferences")) }
        }
        .buttonStyle(SlotButtonStyle(kind: .primary, fullWidth: true, height: 52))
        .padding(.horizontal, 20).padding(.top, 14).padding(.bottom, 12)
        .background(SpareBirdsColor.ground)
    }

    private func question(_ text: String) -> some View {
        Text(text).font(Typeface.hind(16, .bold)).foregroundStyle(SpareBirdsColor.ink)
            .padding(.top, 18).padding(.bottom, 10)
            .accessibilityAddTraits(.isHeader)
    }

    private func skip() {
        if onboarding { Task { await model.finishOnboarding() } } else { onDone?() }
    }

    private func save() async {
        saving = true
        prefs.availability = grid.string
        if prefs.scope == .city {
            // Blank, too short, or the profile's own city means "follow my profile city".
            let c = String(cityText.trimmingCharacters(in: .whitespacesAndNewlines).prefix(60))
            prefs.city = c.count < 2 || c.caseInsensitiveCompare(model.profileCity) == .orderedSame ? nil : c
        }
        await model.savePreferences(prefs)
        if prefs.scope == .nearby, model.location.isUndetermined { model.location.requestPermission() }
        if onboarding { await model.finishOnboarding() }
        saving = false
        if !onboarding { onDone?() }
    }
}

/// The 7 × 3 availability grid (Mon→Sun × morning/afternoon/evening).
struct AvailabilityGridView: View {
    @Binding var grid: AvailabilityGrid

    var body: some View {
        Grid(horizontalSpacing: 5, verticalSpacing: 5) {
            GridRow {
                Color.clear.frame(width: 64, height: 1)
                ForEach(0..<7, id: \.self) { d in
                    Text(AvailabilityGrid.dayInitials[d]).font(Typeface.hind(12, .semibold)).foregroundStyle(SpareBirdsColor.ink3)
                        .accessibilityHidden(true)
                }
            }
            ForEach(AvailabilityGrid.Period.allCases, id: \.self) { p in
                GridRow {
                    Text(p.label).font(Typeface.hind(12, .semibold)).foregroundStyle(SpareBirdsColor.ink3)
                        .lineLimit(1).minimumScaleFactor(0.7)
                        .gridColumnAlignment(.leading)
                        .accessibilityHidden(true)
                    ForEach(0..<7, id: \.self) { d in
                        let on = grid[d, p]
                        Button { grid.toggle(day: d, period: p) } label: {
                            RoundedRectangle(cornerRadius: 7, style: .continuous)
                                .fill(on ? SpareBirdsColor.board : SpareBirdsColor.surface)
                                .overlay { if !on { RoundedRectangle(cornerRadius: 7, style: .continuous).strokeBorder(SpareBirdsColor.line2) } }
                                .frame(height: 30)
                                .frame(minHeight: 44)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("\(AvailabilityGrid.dayNames[d]) \(p.label.lowercased())")
                        .accessibilityValue(on ? "Free" : "Busy")
                        .accessibilityAddTraits(on ? [.isToggle, .isSelected] : .isToggle)
                    }
                }
            }
        }
    }
}
