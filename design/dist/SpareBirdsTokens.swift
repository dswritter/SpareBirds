// Generated from design/tokens.json by design/build-tokens.mjs. Do not edit by hand.
import SwiftUI

public enum SpareBirdsColor {
    public static let board = Color(red: 0.0863, green: 0.2039, blue: 0.5412)
    public static let boardInk = Color(red: 0.0510, green: 0.1333, blue: 0.3961)
    public static let board2 = Color(red: 0.1647, green: 0.2902, blue: 0.6510)
    public static let yellow = Color(red: 1.0000, green: 0.7765, blue: 0.1686)
    public static let yellowInk = Color(red: 0.2275, green: 0.1647, blue: 0.0000)
    public static let ground = Color(red: 0.9333, green: 0.9451, blue: 0.9686)
    public static let surface = Color(red: 1.0000, green: 1.0000, blue: 1.0000)
    public static let ink = Color(red: 0.0667, green: 0.0902, blue: 0.1647)
    public static let ink2 = Color(red: 0.2902, green: 0.3216, blue: 0.4078)
    public static let ink3 = Color(red: 0.3608, green: 0.3922, blue: 0.4745)
    public static let line = Color(red: 0.8627, green: 0.8824, blue: 0.9216)
    public static let line2 = Color(red: 0.7882, green: 0.8157, blue: 0.8706)
    public static let ok = Color(red: 0.0706, green: 0.4784, blue: 0.2706)
    public static let okBg = Color(red: 0.8941, green: 0.9569, blue: 0.9176)
    public static let warn = Color(red: 0.5608, green: 0.3294, blue: 0.0000)
    public static let warnBg = Color(red: 1.0000, green: 0.9451, blue: 0.8392)
    public static let bad = Color(red: 0.7059, green: 0.1373, blue: 0.1098)
    public static let bizBg = Color(red: 0.8941, green: 0.9176, blue: 0.9843)
}

public enum SlotCategory: String, CaseIterable, Codable {
    case events
    case promo
    case tuition
    case remote

    public var fill: Color {
        switch self {
        case .events: return Color(red: 0.8275, green: 0.1490, blue: 0.1176)
        case .promo: return Color(red: 0.9137, green: 0.6588, blue: 0.0000)
        case .tuition: return Color(red: 0.0706, green: 0.4784, blue: 0.2706)
        case .remote: return Color(red: 0.1529, green: 0.3373, blue: 0.8157)
        }
    }

    public var text: Color {
        switch self {
        case .events: return Color(red: 1.0000, green: 1.0000, blue: 1.0000)
        case .promo: return Color(red: 0.2275, green: 0.1647, blue: 0.0000)
        case .tuition: return Color(red: 1.0000, green: 1.0000, blue: 1.0000)
        case .remote: return Color(red: 1.0000, green: 1.0000, blue: 1.0000)
        }
    }

    public var label: String {
        switch self {
        case .events: return "Events"
        case .promo: return "Promo & errands"
        case .tuition: return "Tuition"
        case .remote: return "Remote skills"
        }
    }
}

public enum SpareBirdsRadius {
    public static let chip: CGFloat = 999
    public static let control: CGFloat = 10
    public static let card: CGFloat = 12
    public static let sheet: CGFloat = 24
    public static let board: CGFloat = 7
}

public enum SpareBirdsSpace {
    public static let xs: CGFloat = 4
    public static let sm: CGFloat = 8
    public static let md: CGFloat = 12
    public static let lg: CGFloat = 16
    public static let xl: CGFloat = 24
    public static let xxl: CGFloat = 32
}

public enum BoardSize {
    public static let sm: CGFloat = 12.5
    public static let md: CGFloat = 15
    public static let lg: CGFloat = 24
    public static let xl: CGFloat = 27
}

public enum SpareBirdsFont {
    public static let display = "AlfaSlabOne-Regular"
    public static let ui = "Hind"
}
