import SwiftUI

extension SlotCategory: @unchecked Sendable {}
extension SlotCategory: Identifiable { public var id: String { rawValue } }
extension SlotCategory {
    /// Chip label on the Post screen ("Promo" rather than "Promo & errands").
    var shortLabel: String {
        switch self {
        case .events: "Events"
        case .promo: "Promo"
        case .tuition: "Tuition"
        case .remote: "Remote"
        }
    }
    /// The promo board uses dark text with a light letterpress shadow.
    var boardShadow: Color { self == .promo ? .white.opacity(0.45) : .black.opacity(0.32) }
}

/// Colours used by the mockup that aren't in tokens.json (neutral tints of the token palette).
enum Palette {
    static let segTrack = Color(hex: 0xE2E6EF)
    static let segBadge = Color(hex: 0xD3D9E6)
    static let soft = Color(hex: 0xF4F6FA)
    static let guest = Color(hex: 0xFFF6DC)
    static let info = Color(hex: 0xE8EDFB)
    static let selectedCheck = Color(hex: 0xF3F6FE)
    static let muted = Color(hex: 0xE9ECF3)
    static let onBoardSoft = Color(hex: 0xD2DAF5)
    static let onBoardOK = Color(hex: 0x9BE3B9)
    static let gear = Color(hex: 0xC9D3F2)
    static let missLine = Color(hex: 0xF0C4C1)
    static let progressOff = Color(hex: 0xD5DBE7)
    static let red = Color(hex: 0xD3261E), green = Color(hex: 0x127A45), blue = Color(hex: 0x2756D0), mustard = Color(hex: 0xE9A800)
}

extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

extension PostKind {
    var tint: (bg: Color, fg: Color, dot: Color) {
        switch self {
        case .story: (Color(hex: 0xFDE8E6), Color(hex: 0xA61F18), Palette.red)
        case .tip: (Color(hex: 0xE2F3E9), Color(hex: 0x0F6A3B), Palette.green)
        case .question: (Color(hex: 0xE5ECFB), Color(hex: 0x1F46A8), Palette.blue)
        case .shoutout: (Color(hex: 0xFFF1D0), Color(hex: 0x7A4D00), Palette.mustard)
        }
    }
}

// MARK: - Fonts

/// Hind for all UI; Alfa Slab One only for boards, the wordmark and big numbers.
/// Every size scales with Dynamic Type through `relativeTo:`.
enum Typeface {
    static func hind(_ size: CGFloat, _ weight: Font.Weight = .regular, relativeTo style: Font.TextStyle = .body) -> Font {
        let name: String = switch weight {
        case .bold, .heavy, .black: "Hind-Bold"
        case .semibold: "Hind-SemiBold"
        case .medium: "Hind-Medium"
        default: "Hind-Regular"
        }
        return .custom(name, size: size, relativeTo: style)
    }

    static func slab(_ size: CGFloat, relativeTo style: Font.TextStyle = .title) -> Font {
        .custom(SpareBirdsFont.display, size: size, relativeTo: style)
    }

    static let title = hind(26, .bold, relativeTo: .title)
    static let heading = hind(20, .bold, relativeTo: .title3)
    static let body = hind(16, .regular, relativeTo: .body)
    static let label = hind(14, .semibold, relativeTo: .subheadline)
    static let caption = hind(13, .medium, relativeTo: .caption)
}

// MARK: - Shadows & surfaces

extension View {
    /// `--shadow` from the mockup.
    func cardShadow() -> some View {
        shadow(color: SpareBirdsColor.ink.opacity(0.06), radius: 1, y: 1)
            .shadow(color: SpareBirdsColor.ink.opacity(0.14), radius: 12, y: 8)
    }

    func surfaceCard(radius: CGFloat = 16, padding: CGFloat = 14) -> some View {
        self.padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: radius, style: .continuous))
            .cardShadow()
    }

    /// Keeps hit areas at least 44 × 44 pt.
    func minTouchTarget() -> some View { frame(minWidth: 44, minHeight: 44).contentShape(Rectangle()) }
}

// MARK: - Board (the signature)

enum BoardStyle { case xs, sm, md, lg, xl }

/// A time slot lettered as a painted board.
struct Board: View {
    let text: String
    var category: SlotCategory?
    var style: BoardStyle = .md
    var spoken: String?

    var body: some View {
        let (size, h, v, r, shadow): (CGFloat, CGFloat, CGFloat, CGFloat, CGFloat) = switch style {
        case .xs: (11, 7, 5.5, 5, 1.2)
        case .sm: (BoardSize.sm, 9, 6.5, 6, 1.5)
        case .md: (BoardSize.md, 12, 8.5, SpareBirdsRadius.board, 1.5)
        case .lg: (BoardSize.lg, 16, 12, 10, 2)
        case .xl: (BoardSize.xl, 18, 14.5, 12, 3)
        }
        Text(text)
            .font(Typeface.slab(size, relativeTo: style == .xl || style == .lg ? .title : .footnote))
            .tracking(size * 0.02)
            .lineLimit(1)
            .minimumScaleFactor(0.6)
            .foregroundStyle(category?.text ?? .white)
            .shadow(color: category?.boardShadow ?? .black.opacity(0.32), radius: 0, x: shadow, y: shadow)
            .padding(.horizontal, h)
            .padding(.vertical, v)
            .background(category?.fill ?? SpareBirdsColor.board, in: RoundedRectangle(cornerRadius: r, style: .continuous))
            .fixedSize(horizontal: true, vertical: false)
            .accessibilityElement()
            .accessibilityLabel(spoken ?? text)
    }
}

struct Wordmark: View {
    var size: CGFloat = 24
    var onLight = false
    var body: some View {
        Text("SpareBirds")
            .font(Typeface.slab(size, relativeTo: .largeTitle))
            .tracking(size * 0.01)
            .foregroundStyle(onLight ? SpareBirdsColor.board : SpareBirdsColor.yellow)
            .shadow(color: onLight ? SpareBirdsColor.yellow : SpareBirdsColor.boardInk, radius: 0, x: 2, y: 2)
            .accessibilityAddTraits(.isHeader)
    }
}

// MARK: - Buttons

struct SlotButtonStyle: ButtonStyle {
    enum Kind { case primary, yellow, ghost, onBoard }
    var kind: Kind = .primary
    var small = false
    var fullWidth = false
    var height: CGFloat?

    func makeBody(configuration: Configuration) -> some View {
        let pressed = configuration.isPressed
        configuration.label
            .font(Typeface.hind(small ? 14 : 16, .semibold, relativeTo: small ? .subheadline : .body))
            .padding(.horizontal, small ? 14 : 18)
            .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: height ?? (small ? 36 : 44))
            .foregroundStyle(fg)
            .background(bg(pressed), in: RoundedRectangle(cornerRadius: small ? 8 : 10, style: .continuous))
            .overlay {
                if kind == .ghost {
                    RoundedRectangle(cornerRadius: small ? 8 : 10, style: .continuous).strokeBorder(SpareBirdsColor.line2)
                }
            }
            .offset(y: pressed ? 1 : 0)
            .contentShape(Rectangle())
            .frame(minHeight: 44)
    }

    private var fg: Color {
        switch kind {
        case .primary, .onBoard: .white
        case .yellow: SpareBirdsColor.yellowInk
        case .ghost: SpareBirdsColor.ink
        }
    }
    private func bg(_ pressed: Bool) -> Color {
        switch kind {
        case .primary: pressed ? SpareBirdsColor.boardInk : SpareBirdsColor.board
        case .yellow: pressed ? Color(hex: 0xF5B800) : SpareBirdsColor.yellow
        case .ghost: pressed ? Color(hex: 0xF6F8FC) : SpareBirdsColor.surface
        case .onBoard: pressed ? SpareBirdsColor.boardInk : .clear
        }
    }
}

extension ButtonStyle where Self == SlotButtonStyle {
    static var primary: SlotButtonStyle { .init(kind: .primary) }
    static var primaryFull: SlotButtonStyle { .init(kind: .primary, fullWidth: true, height: 50) }
    static var yellowFull: SlotButtonStyle { .init(kind: .yellow, fullWidth: true, height: 52) }
    static var ghost: SlotButtonStyle { .init(kind: .ghost) }
    static var ghostSmall: SlotButtonStyle { .init(kind: .ghost, small: true) }
    static var primarySmall: SlotButtonStyle { .init(kind: .primary, small: true) }
}

struct LinkText: View {
    let text: String
    var body: some View {
        Text(text).font(Typeface.hind(15, .semibold)).underline().foregroundStyle(SpareBirdsColor.board)
    }
}

// MARK: - Chips, tags, avatars

struct Chip: View {
    let title: String
    var dot: Color?
    var selected = false
    var compact = false
    var action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if let dot {
                    RoundedRectangle(cornerRadius: 3).fill(dot).frame(width: 9, height: 9)
                        .overlay(RoundedRectangle(cornerRadius: 3).strokeBorder(.white, lineWidth: selected ? 1.5 : 0))
                }
                Text(title).font(Typeface.hind(compact ? 13.5 : 14, .medium, relativeTo: .subheadline))
            }
            .padding(.horizontal, 13)
            .frame(minHeight: compact ? 32 : 34)
            .foregroundStyle(selected ? .white : SpareBirdsColor.ink2)
            .background(selected ? SpareBirdsColor.board : SpareBirdsColor.surface, in: Capsule())
            .overlay { if !selected { Capsule().strokeBorder(SpareBirdsColor.line2) } }
            .frame(minHeight: 44)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct Tag: View {
    enum Kind { case ok, warn, muted, biz, bad }
    let text: String
    var kind: Kind = .muted
    var icon: String?
    var body: some View {
        HStack(spacing: 5) {
            if let icon { Image(systemName: icon).font(.system(size: 11, weight: .bold)) }
            Text(text).font(Typeface.hind(12.5, .semibold, relativeTo: .caption))
        }
        .padding(.horizontal, 9).padding(.vertical, 3)
        .foregroundStyle(fg).background(bg, in: Capsule())
        .fixedSize()
    }
    private var fg: Color {
        switch kind {
        case .ok: SpareBirdsColor.ok
        case .warn: SpareBirdsColor.warn
        case .muted: SpareBirdsColor.ink2
        case .biz: SpareBirdsColor.board
        case .bad: SpareBirdsColor.bad
        }
    }
    private var bg: Color {
        switch kind {
        case .ok: SpareBirdsColor.okBg
        case .warn: SpareBirdsColor.warnBg
        case .muted: Palette.muted
        case .biz: SpareBirdsColor.bizBg
        case .bad: Color(hex: 0xFDE8E6)
        }
    }
}

struct Avatar: View {
    let name: String
    var square = false
    var size: CGFloat = 36
    var ring: Color?

    private static let colors: [(Color, Color)] = [
        (Palette.mustard, SpareBirdsColor.yellowInk), (Palette.green, .white), (Palette.blue, .white),
        (Palette.red, .white), (SpareBirdsColor.board2, .white),
    ]

    var body: some View {
        let pair = Self.colors[abs(name.unicodeScalars.reduce(0) { $0 &+ Int($1.value) }) % Self.colors.count]
        let shape = RoundedRectangle(cornerRadius: square ? size * 0.25 : size / 2, style: .continuous)
        Text(Fmt.initials(name))
            .font(Typeface.hind(size * 0.38, .bold, relativeTo: .caption))
            .foregroundStyle(pair.1)
            .frame(width: size, height: size)
            .background(pair.0, in: shape)
            .overlay { if let ring { shape.strokeBorder(ring, lineWidth: 3).padding(-3) } }
            .accessibilityHidden(true)
    }
}

struct Verified: View {
    var text = "ID verified"
    var onBoard = false
    var body: some View {
        Label(text, systemImage: "checkmark.shield")
            .font(Typeface.hind(13, .semibold, relativeTo: .caption))
            .foregroundStyle(onBoard ? Palette.onBoardOK : SpareBirdsColor.ok)
            .labelStyle(TightLabel())
    }
}

struct TightLabel: LabelStyle {
    var spacing: CGFloat = 4
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: spacing) { configuration.icon.imageScale(.small); configuration.title }
    }
}

// MARK: - Segmented control (mockup `.seg`)

struct Segmented<T: Hashable>: View {
    let options: [T]
    @Binding var selection: T
    let label: (T) -> String
    var badge: ((T) -> Int?)?
    var accessibilityName: String

    var body: some View {
        HStack(spacing: 0) {
            ForEach(options, id: \.self) { opt in
                let on = opt == selection
                Button { withAnimation(.snappy(duration: 0.2)) { selection = opt } } label: {
                    HStack(spacing: 6) {
                        Text(label(opt)).font(Typeface.hind(14, .semibold, relativeTo: .subheadline))
                        if let n = badge?(opt) {
                            Text("\(n)").font(Typeface.hind(12, .semibold, relativeTo: .caption))
                                .padding(.horizontal, 6).frame(minWidth: 20, minHeight: 19)
                                .foregroundStyle(on ? .white : SpareBirdsColor.ink2)
                                .background(on ? SpareBirdsColor.board : Palette.segBadge, in: Capsule())
                        }
                    }
                    .frame(maxWidth: .infinity, minHeight: 38)
                    .foregroundStyle(on ? SpareBirdsColor.board : SpareBirdsColor.ink2)
                    .background {
                        if on {
                            RoundedRectangle(cornerRadius: 8, style: .continuous).fill(SpareBirdsColor.surface)
                                .shadow(color: SpareBirdsColor.ink.opacity(0.15), radius: 1.5, y: 1)
                        }
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? .isSelected : [])
                .accessibilityLabel(badge?(opt).map { "\(label(opt)), \($0)" } ?? label(opt))
            }
        }
        .padding(3)
        .background(Palette.segTrack, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
        .accessibilityElement(children: .contain)
        .accessibilityLabel(accessibilityName)
    }
}

// MARK: - Check card (mockup `.check`)

struct CheckCard: View {
    let title: String
    let detail: String
    @Binding var isOn: Bool
    var compact = false

    var body: some View {
        Button { isOn.toggle() } label: {
            HStack(alignment: .top, spacing: 12) {
                RoundedRectangle(cornerRadius: 6)
                    .fill(isOn ? SpareBirdsColor.board : .clear)
                    .overlay { if !isOn { RoundedRectangle(cornerRadius: 6).strokeBorder(SpareBirdsColor.line2, lineWidth: 2) } }
                    .overlay { if isOn { Image(systemName: "checkmark").font(.system(size: 12, weight: .heavy)).foregroundStyle(.white) } }
                    .frame(width: 22, height: 22).padding(.top, 1)
                VStack(alignment: .leading, spacing: 1) {
                    Text(title).font(Typeface.hind(15, .bold)).foregroundStyle(SpareBirdsColor.ink)
                    Text(detail).font(Typeface.hind(13, .regular, relativeTo: .caption)).foregroundStyle(SpareBirdsColor.ink3)
                        .multilineTextAlignment(.leading)
                }
                Spacer(minLength: 0)
            }
            .padding(compact ? 12 : 14)
            .background(isOn ? Palette.selectedCheck : SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(isOn ? SpareBirdsColor.board : SpareBirdsColor.line2, lineWidth: isOn ? 2 : 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
        .accessibilityHint(detail)
        .accessibilityValue(isOn ? "On" : "Off")
        .accessibilityAddTraits(.isToggle)
    }
}

// MARK: - Small pieces

struct SectionLabel: View {
    let text: String
    var body: some View {
        Text(text.uppercased())
            .font(Typeface.hind(13, .bold, relativeTo: .footnote)).tracking(0.5)
            .foregroundStyle(SpareBirdsColor.ink3)
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityAddTraits(.isHeader)
    }
}

struct Notice: View {
    let icon: String
    let text: String
    var info = true
    var actionTitle: String?
    var action: (() -> Void)?
    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: icon).font(.system(size: 15, weight: .semibold)).padding(.top, 1).accessibilityHidden(true)
            (Text(text + " ") + Text(actionTitle ?? "").underline().bold())
                .font(Typeface.hind(14, .regular, relativeTo: .subheadline))
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(info ? SpareBirdsColor.board : SpareBirdsColor.warn)
        .padding(12)
        .background(info ? Palette.info : SpareBirdsColor.warnBg, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        .contentShape(Rectangle())
        .onTapGesture { action?() }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(action != nil ? .isButton : [])
    }
}

struct FieldLabel: View {
    let text: String
    var body: some View { Text(text).font(Typeface.hind(14, .semibold, relativeTo: .subheadline)).foregroundStyle(SpareBirdsColor.ink) }
}

struct InputBox: ViewModifier {
    func body(content: Content) -> some View {
        content
            .font(Typeface.body)
            .padding(.horizontal, 14)
            .frame(minHeight: 46)
            .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(SpareBirdsColor.line2))
    }
}
extension View { func inputBox() -> some View { modifier(InputBox()) } }

struct EmptyState: View {
    let icon: String
    let title: String
    let message: String
    var actionTitle: String?
    var action: (() -> Void)?
    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: icon).font(.system(size: 34, weight: .semibold)).foregroundStyle(SpareBirdsColor.board2)
                .accessibilityHidden(true)
            Text(title).font(Typeface.heading).foregroundStyle(SpareBirdsColor.ink).multilineTextAlignment(.center)
            Text(message).font(Typeface.hind(15)).foregroundStyle(SpareBirdsColor.ink2).multilineTextAlignment(.center)
            if let actionTitle, let action {
                Button(actionTitle, action: action).buttonStyle(.primary).padding(.top, 4)
            }
        }
        .padding(24)
        .frame(maxWidth: .infinity)
    }
}

/// Shown on data screens when Secrets.xcconfig is missing.
struct BackendNotConfigured: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Label("Backend not configured", systemImage: "wrench.and.screwdriver")
                .font(Typeface.hind(17, .bold)).foregroundStyle(SpareBirdsColor.warn).labelStyle(TightLabel(spacing: 8))
            Text("This build has no Supabase project yet. Copy ios/Config/Secrets.example.xcconfig to Secrets.xcconfig, add SUPABASE_URL and SUPABASE_ANON_KEY, then rebuild.")
                .font(Typeface.hind(14.5)).foregroundStyle(SpareBirdsColor.ink2)
        }
        .padding(16)
        .background(SpareBirdsColor.warnBg, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

/// The phone number field with the +91 prefix.
struct PhoneField: View {
    @Binding var digits: String
    var focused: FocusState<Bool>.Binding
    var body: some View {
        HStack(spacing: 0) {
            Text("+91").font(Typeface.hind(16, .semibold)).padding(.horizontal, 12).frame(maxHeight: .infinity)
                .background(Color(hex: 0xF3F5FA))
                .overlay(alignment: .trailing) { Rectangle().fill(SpareBirdsColor.line).frame(width: 1) }
                .accessibilityHidden(true)
            TextField("Your mobile number", text: $digits)
                .keyboardType(.numberPad).textContentType(.telephoneNumber)
                .font(Typeface.hind(16, .medium)).tracking(0.3)
                .padding(.horizontal, 12)
                .focused(focused)
                .accessibilityLabel("Mobile number, plus 91")
                .onChange(of: digits) { _, v in
                    let d = String(v.filter(\.isNumber).prefix(10))
                    if d != v { digits = d }
                }
        }
        .frame(minHeight: 50)
        .background(SpareBirdsColor.surface)
        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(SpareBirdsColor.board, lineWidth: 1.5))
        .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(Color(red: 39/255, green: 86/255, blue: 208/255).opacity(0.14)).padding(-3))
    }
}

/// "Continue with Google" with the four-colour ring from the mockup.
struct GoogleButton: View {
    var action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                Circle()
                    .strokeBorder(AngularGradient(colors: [Color(hex: 0xEA4335), Color(hex: 0xFBBC05), Color(hex: 0x34A853), Color(hex: 0x4285F4), Color(hex: 0xEA4335)], center: .center), lineWidth: 5)
                    .frame(width: 18, height: 18).accessibilityHidden(true)
                Text("Continue with Google").font(Typeface.hind(16, .semibold))
            }
            .foregroundStyle(SpareBirdsColor.ink)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(SpareBirdsColor.surface, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).strokeBorder(SpareBirdsColor.line2))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

struct OrDivider: View {
    var body: some View {
        HStack(spacing: 12) {
            Rectangle().fill(SpareBirdsColor.line).frame(height: 1)
            Text("or").font(Typeface.hind(13)).foregroundStyle(SpareBirdsColor.ink3)
            Rectangle().fill(SpareBirdsColor.line).frame(height: 1)
        }
        .accessibilityHidden(true)
    }
}
