import Foundation

/// Backend configuration read from Info.plist, which is filled from `Config/Secrets.xcconfig`.
/// The app launches without it and shows "Backend not configured".
struct AppConfig: Sendable, Equatable {
    let supabaseURL: URL
    let supabaseAnonKey: String
    /// Native Google sign-in. Optional; without it the Google button explains it isn't set up.
    let googleClientID: String?
    let googleServerClientID: String?

    /// The launch city, used when the person declines location.
    static let defaultCity = "Bengaluru"
    static let authCallbackURL = URL(string: "sparebirds://auth-callback")!

    /// Reads the bundle's Info.plist. Returns `nil` when the Supabase values are missing or still placeholders.
    static func load(from info: [String: Any] = Bundle.main.infoDictionary ?? [:]) -> AppConfig? {
        guard let rawURL = clean(info["SUPABASE_URL"]),
              let url = URL(string: rawURL),
              url.scheme == "https" || url.scheme == "http",
              let host = url.host, !host.isEmpty, !host.contains("your-project-ref"),
              let key = clean(info["SUPABASE_ANON_KEY"]), !key.hasPrefix("your-")
        else { return nil }
        return AppConfig(
            supabaseURL: url,
            supabaseAnonKey: key,
            googleClientID: clean(info["GOOGLE_IOS_CLIENT_ID"]),
            googleServerClientID: clean(info["GOOGLE_WEB_CLIENT_ID"])
        )
    }

    /// Treats empty strings and unexpanded `$(VAR)` build settings as missing.
    private static func clean(_ value: Any?) -> String? {
        guard let s = (value as? String)?.trimmingCharacters(in: .whitespacesAndNewlines),
              !s.isEmpty, !s.hasPrefix("$(") else { return nil }
        return s
    }
}
