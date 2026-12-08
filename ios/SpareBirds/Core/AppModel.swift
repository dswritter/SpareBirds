import Foundation
import Observation
import SwiftUI

enum AppTab: Hashable, CaseIterable {
    case explore, mySlots, post, community, profile
    var title: String {
        switch self {
        case .explore: "Explore"
        case .mySlots: "My nest"
        case .post: "Post"
        case .community: "Community"
        case .profile: "Profile"
        }
    }
    var icon: String {
        switch self {
        case .explore: "safari"
        case .mySlots: "calendar"
        case .post: "plus"
        case .community: "bubble.left.and.bubble.right"
        case .profile: "person"
        }
    }
}

/// Something a guest tried to do. The sign-in gate keeps it and the app re-runs it after sign-in.
enum PendingAction: Hashable, Sendable {
    case book(SlotContext)
    case save(SlotContext)
    case post
    case write
    case like(UUID)
    case reply(UUID)
    case viewMine

    var gateTitle: String {
        switch self {
        case .book: "Sign in to book"
        case .save: "Sign in to save this slot"
        case .post: "Sign in to post a slot"
        case .write: "Sign in to write a post"
        case .like: "Sign in to like posts"
        case .reply: "Sign in to reply"
        case .viewMine: "Sign in to see your slots"
        }
    }

    var slot: SlotContext? {
        switch self {
        case .book(let s), .save(let s): s
        default: nil
        }
    }
}

struct GateRequest: Identifiable, Hashable {
    let id = UUID()
    let action: PendingAction
}

enum AppPhase: Equatable { case welcome, preferences, main }

@MainActor @Observable
final class AppModel {
    let service: (any SpareBirdsService)?
    let config: AppConfig?
    let location = LocationProvider()
    let push: any PushRegistering

    var phase: AppPhase
    var tab: AppTab = .explore
    var userID: UUID?
    var profile: Profile?
    var preferences: Preferences
    var gate: GateRequest?
    var showPostComposer = false
    var showCommunityComposer = false
    var toast: Toast?
    /// Bumped after a booking or post so lists refresh.
    var dataVersion = 0
    /// Slot to open in Explore after a resumed action.
    var focusSlotID: UUID?
    private(set) var savedSlotIDs: Set<UUID>

    struct Toast: Identifiable, Equatable {
        let id = UUID()
        let text: String
        var isError = false
    }

    var isConfigured: Bool { service != nil }
    var isSignedIn: Bool { userID != nil }
    var isBusiness: Bool { profile?.isBusiness ?? false }

    private let defaults: UserDefaults
    private var authTask: Task<Void, Never>?

    init(service: (any SpareBirdsService)?, config: AppConfig?, defaults: UserDefaults = .standard,
         push: any PushRegistering = NoPushRegistration()) {
        self.service = service
        self.config = config
        self.defaults = defaults
        self.push = push
        self.phase = defaults.bool(forKey: Keys.onboarded) ? .main : .welcome
        if let data = defaults.data(forKey: Keys.prefs), let p = try? JSONDecoder().decode(Preferences.self, from: data) {
            preferences = p
        } else {
            preferences = .default
        }
        let saved = (defaults.array(forKey: Keys.saved) as? [String]) ?? []
        savedSlotIDs = Set(saved.compactMap(UUID.init(uuidString:)))
    }

    private enum Keys {
        static let onboarded = "sparebirds.onboarded"
        static let prefs = "sparebirds.preferences"
        static let saved = "sparebirds.savedSlots"
    }

    // MARK: Session

    func start() {
        guard let service, authTask == nil else { return }
        authTask = Task { [weak self] in
            for await uid in service.authEvents() {
                await self?.sessionChanged(uid)
            }
        }
    }

    private func sessionChanged(_ uid: UUID?) async {
        let changed = uid != userID
        userID = uid
        guard changed else { return }
        if let uid {
            await loadProfile()
            await push.register(userID: uid)
            if let p = try? await service?.preferences() { preferences = p; persistPrefs() }
        } else {
            profile = nil
            await push.unregister()
        }
        dataVersion += 1
    }

    func loadProfile() async {
        guard let service, isSignedIn else { return }
        profile = try? await service.myProfile()
    }

    /// Called by the sign-in UIs after a successful OTP / Apple / Google sign-in.
    func didSignIn() async {
        if let service, let uid = await service.currentUserID { await sessionChanged(uid) }
        if let g = gate {
            gate = nil
            try? await Task.sleep(for: .milliseconds(350)) // let the sheet dismiss
            await resume(g.action)
        } else if phase == .welcome {
            // The auth stream may still be loading prefs, so ask the server directly if we don't know yet.
            if preferences.onboardedAt == nil, isSignedIn, let p = try? await service?.preferences() {
                preferences = p; persistPrefs()
            }
            if preferences.onboardedAt != nil {
                // Already onboarded on another device or install; don't ask again.
                defaults.set(true, forKey: Keys.onboarded)
                phase = .main
            } else {
                phase = .preferences
            }
        }
    }

    func skipSignIn() {
        phase = .preferences
    }

    /// Called when first-run preferences are saved or skipped. Signed-in users are marked onboarded on the server too.
    func finishOnboarding() async {
        defaults.set(true, forKey: Keys.onboarded)
        phase = .main
        if isSignedIn, let service, (try? await service.markOnboarded()) != nil {
            preferences.onboardedAt = .now
        }
    }

    func signOut() async {
        try? await service?.signOut()
        await sessionChanged(nil)
        tab = .explore
    }

    // MARK: Gate

    /// Returns true when the action can run now; otherwise opens the sign-in gate and remembers it.
    func requireSignIn(for action: PendingAction) -> Bool {
        if isSignedIn { return true }
        gate = GateRequest(action: action)
        return false
    }

    func resume(_ action: PendingAction) async {
        switch action {
        case .book(let slot):
            tab = .explore
            focusSlotID = slot.id
            await book(slot)
        case .save(let slot):
            tab = .explore
            toggleSave(slot.id, on: true)
        case .post:
            showPostComposer = true
        case .write:
            tab = .community
            showCommunityComposer = true
        case .like, .reply:
            tab = .community
        case .viewMine:
            tab = .mySlots
        }
    }

    // MARK: Actions shared by screens

    @discardableResult
    func book(_ slot: SlotContext) async -> Bool {
        guard let service else { show(AppError.notConfigured); return false }
        guard requireSignIn(for: .book(slot)) else { return false }
        if isBusiness { show(AppError.server(.businessCannotApply)); return false }
        do {
            let app = try await service.bookSlot(slot.id, note: nil)
            switch app.status {
            case .confirmed: toast = Toast(text: "Booked: \(slot.title). Seat \(app.seatNo.map(String.init) ?? "held").")
            case .waitlisted: toast = Toast(text: "That slot is full, so you're on the waitlist.")
            case .applied: toast = Toast(text: "Applied. The poster will confirm.")
            default: toast = Toast(text: "Done.")
            }
            dataVersion += 1
            return true
        } catch {
            handle(error, retry: .book(slot))
            return false
        }
    }

    func toggleSave(_ id: UUID, on: Bool? = nil) {
        let want = on ?? !savedSlotIDs.contains(id)
        if want { savedSlotIDs.insert(id) } else { savedSlotIDs.remove(id) }
        defaults.set(savedSlotIDs.map(\.uuidString), forKey: Keys.saved)
        if want { toast = Toast(text: "Saved. Find it in My nest.") }
    }

    func isSaved(_ id: UUID) -> Bool { savedSlotIDs.contains(id) }

    func openPost() {
        guard requireSignIn(for: .post) else { return }
        showPostComposer = true
    }

    func savePreferences(_ p: Preferences) async {
        preferences = p
        persistPrefs()
        if isSignedIn { try? await service?.savePreferences(p) }
        dataVersion += 1
    }

    private func persistPrefs() {
        if let d = try? JSONEncoder().encode(preferences) { defaults.set(d, forKey: Keys.prefs) }
    }

    /// Shows mapped copy; on AUTH_REQUIRED opens the gate and keeps the action.
    func handle(_ error: Error, retry: PendingAction? = nil) {
        let e = AppError.from(error)
        if e.isAuthRequired, let retry {
            gate = GateRequest(action: retry)
            return
        }
        show(e)
    }

    func show(_ e: AppError) { toast = Toast(text: e.message, isError: true) }

    var cityForExplore: String { preferences.city ?? profileCity }
    var profileCity: String { profile?.city ?? AppConfig.defaultCity }
}
