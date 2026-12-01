import SwiftUI

/// Screen 4: the sign-in sheet a guest sees on Book / Post / Save, keeping the slot in view.
/// After sign-in `AppModel.didSignIn()` dismisses it and re-runs the pending action.
struct SignInGateSheet: View {
    let request: GateRequest
    @Environment(AppModel.self) private var model

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                Text(request.action.gateTitle)
                    .font(Typeface.hind(22, .bold, relativeTo: .title2)).foregroundStyle(SpareBirdsColor.ink)
                    .accessibilityAddTraits(.isHeader)
                Text(request.action.slot == nil
                     ? "Takes 20 seconds. Then you'll land right back where you were."
                     : "Takes 20 seconds. Then you'll land right back on this slot.")
                    .font(Typeface.hind(14.5)).foregroundStyle(SpareBirdsColor.ink2).padding(.top, 4)

                if let slot = request.action.slot {
                    HStack(spacing: 12) {
                        Board(text: Fmt.board(slot.startsAt, slot.endsAt, compact: true), category: slot.category, style: .sm,
                              spoken: Fmt.spokenRange(slot.startsAt, slot.endsAt))
                        VStack(alignment: .leading, spacing: 0) {
                            Text(slot.title).font(Typeface.hind(14.5, .bold)).foregroundStyle(SpareBirdsColor.ink).lineLimit(2)
                            Text("\(slot.posterName) · \(Fmt.rupees(slot.pay))")
                                .font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(10)
                    .background(Palette.soft, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .padding(.vertical, 12)
                    .accessibilityElement(children: .combine)
                } else {
                    Spacer().frame(height: 14)
                }

                if !model.isConfigured { BackendNotConfigured().padding(.bottom, 12) }
                AuthForm(layout: .gate)

                Button { model.gate = nil } label: { LinkText(text: "Not now, keep exploring") }
                    .minTouchTarget()
                    .frame(maxWidth: .infinity)
                    .padding(.top, 8)
            }
            .padding(.horizontal, 20)
            .padding(.top, 22)
            .padding(.bottom, 24)
        }
        .scrollDismissesKeyboard(.interactively)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationCornerRadius(SpareBirdsRadius.sheet)
        .presentationBackground(SpareBirdsColor.surface)
    }
}
