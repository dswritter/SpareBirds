import AuthenticationServices
import CoreLocation
import CryptoKit
import Foundation
import GoogleSignIn
import UIKit

// MARK: - Location

/// Optional device location for Explore. Explore falls back to the city when this is denied or unknown.
@MainActor @Observable
final class LocationProvider: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var waiters: [CheckedContinuation<CLLocation?, Never>] = []
    private(set) var status: CLAuthorizationStatus
    private(set) var last: CLLocation?

    override init() {
        status = manager.authorizationStatus
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
    }

    var isUndetermined: Bool { status == .notDetermined }
    var isAuthorized: Bool { status == .authorizedWhenInUse || status == .authorizedAlways }

    func requestPermission() { manager.requestWhenInUseAuthorization() }

    /// The current location, or nil if not authorised or it can't be found within a few seconds.
    func current() async -> CLLocation? {
        guard isAuthorized else { return nil }
        if let last, last.timestamp.timeIntervalSinceNow > -300 { return last }
        return await withCheckedContinuation { c in
            waiters.append(c)
            manager.requestLocation()
            Task { [weak self] in
                try? await Task.sleep(for: .seconds(6))
                self?.flush(nil)
            }
        }
    }

    private func flush(_ loc: CLLocation?) {
        let w = waiters; waiters = []
        w.forEach { $0.resume(returning: loc) }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ m: CLLocationManager) {
        let s = m.authorizationStatus
        Task { @MainActor in self.status = s }
    }
    nonisolated func locationManager(_ m: CLLocationManager, didUpdateLocations locs: [CLLocation]) {
        let l = locs.last
        Task { @MainActor in self.last = l; self.flush(l) }
    }
    nonisolated func locationManager(_ m: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in self.flush(nil) }
    }
}

// MARK: - Sign in with Apple

enum AppleNonce {
    static func random(length: Int = 32) -> String {
        let chars = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
        var gen = SystemRandomNumberGenerator()
        return String((0..<length).map { _ in chars.randomElement(using: &gen)! })
    }
    static func sha256(_ s: String) -> String {
        SHA256.hash(data: Data(s.utf8)).map { String(format: "%02x", $0) }.joined()
    }
}

// MARK: - Google (native, then signInWithIdToken)

enum GoogleSignInHelper {
    struct Tokens: Sendable { let idToken: String; let accessToken: String }

    @MainActor
    static func signIn(config: AppConfig) async throws -> Tokens {
        guard let clientID = config.googleClientID else {
            throw AppError.auth("Google sign-in isn't set up in this build yet. Use your phone number.")
        }
        GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID, serverClientID: config.googleServerClientID)
        guard let root = UIApplication.shared.connectedScenes
            .compactMap({ ($0 as? UIWindowScene)?.keyWindow?.rootViewController }).first
        else { throw AppError.unknown }
        var top = root
        while let p = top.presentedViewController { top = p }
        let result = try await GIDSignIn.sharedInstance.signIn(withPresenting: top)
        guard let id = result.user.idToken?.tokenString else { throw AppError.unknown }
        return Tokens(idToken: id, accessToken: result.user.accessToken.tokenString)
    }
}

// MARK: - Push (seam only)

/// APNs is out of scope for now. When the push sender Edge Function exists, implement this to
/// register the device token against the signed-in user, and call it from `AppModel.didSignIn`.
protocol PushRegistering: Sendable {
    func register(userID: UUID) async
    func unregister() async
}

struct NoPushRegistration: PushRegistering {
    func register(userID: UUID) async {}
    func unregister() async {}
}
