import AuthenticationServices
import SwiftUI

/// Phone OTP first, then Apple and Google. Shared by the welcome screen and the sign-in gate.
struct AuthForm: View {
    enum Layout { case full, gate }
    var layout: Layout = .full

    @Environment(AppModel.self) private var model
    @State private var digits = ""
    @State private var name = ""
    @State private var isBusiness = false
    @State private var businessName = ""
    @State private var code = ""
    @State private var codeSent = false
    @State private var busy = false
    @State private var error: String?
    @State private var appleNonce = ""
    @FocusState private var phoneFocused: Bool
    @FocusState private var codeFocused: Bool

    private var phoneE164: String { "+91" + digits }
    private var phoneValid: Bool { digits.count == 10 && "6789".contains(digits.first ?? "0") }
    private var canSend: Bool { phoneValid && (!isBusiness || !businessName.trimmingCharacters(in: .whitespaces).isEmpty) && !busy }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if codeSent { codeStep } else { phoneStep }
            if let error {
                Label(error, systemImage: "exclamationmark.circle")
                    .font(Typeface.hind(14, .medium)).foregroundStyle(SpareBirdsColor.bad)
                    .labelStyle(TightLabel(spacing: 6)).padding(.top, 10)
                    .accessibilityAddTraits(.updatesFrequently)
            }
        }
        .disabled(busy)
        #if DEBUG
        .onAppear {
            if UserDefaults.standard.string(forKey: "demo") == "signin-business" {
                isBusiness = true; businessName = "Brew & Bun Café"; digits = "9845012345"
            }
        }
        #endif
    }

    // MARK: Phone

    @ViewBuilder private var phoneStep: some View {
        if layout == .full {
            FieldLabel(text: "Mobile number").padding(.bottom, 6)
            PhoneField(digits: $digits, focused: $phoneFocused)
            CheckCard(title: "I'm a business", detail: "I'll only post slots and won't apply to any.", isOn: $isBusiness)
                .padding(.top, 10)
            nameField.padding(.top, 12)
            sendButton.padding(.top, 14)
            OrDivider().padding(.vertical, 12)
            socialButtons
        } else {
            PhoneField(digits: $digits, focused: $phoneFocused)
            sendButton.padding(.top, 12)
            socialButtons.padding(.top, 10)
            CheckCard(title: "I'm a business", detail: "Only posting slots, never applying", isOn: $isBusiness, compact: true)
                .padding(.top, 12)
            if isBusiness || !digits.isEmpty { nameField.padding(.top, 10) }
        }
    }

    @ViewBuilder private var nameField: some View {
        VStack(alignment: .leading, spacing: 6) {
            FieldLabel(text: isBusiness ? "Business name" : "Your name")
            if isBusiness {
                TextField("e.g. Brew & Bun Café", text: $businessName)
                    .textContentType(.organizationName).inputBox()
            } else {
                TextField("So posters know who's coming", text: $name)
                    .textContentType(.name).inputBox()
            }
        }
    }

    private var sendButton: some View {
        Button {
            Task { await send() }
        } label: {
            if busy { ProgressView().tint(.white) } else { Text("Send OTP") }
        }
        .buttonStyle(.primaryFull)
        .disabled(!canSend)
        .opacity(canSend || busy ? 1 : 0.55)
        .accessibilityHint(phoneValid ? "Sends a 6-digit code to +91 \(digits)" : "Enter a 10-digit mobile number first")
    }

    @ViewBuilder private var socialButtons: some View {
        VStack(spacing: 10) {
            GoogleButton { Task { await google() } }
            SignInWithAppleButton(.continue) { req in
                appleNonce = AppleNonce.random()
                req.requestedScopes = [.fullName]
                req.nonce = AppleNonce.sha256(appleNonce)
            } onCompletion: { result in
                Task { await apple(result) }
            }
            .signInWithAppleButtonStyle(.black)
            .frame(height: 48)
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
        .disabled(isBusiness)
        .opacity(isBusiness ? 0.45 : 1)
        .overlay(alignment: .bottom) {
            if isBusiness {
                Text("Business accounts sign up with a phone number.")
                    .font(Typeface.caption).foregroundStyle(SpareBirdsColor.ink3)
                    .offset(y: 22)
            }
        }
        .padding(.bottom, isBusiness ? 18 : 0)
    }

    // MARK: Code

    @ViewBuilder private var codeStep: some View {
        Text("Enter the 6-digit code sent to +91 \(digits)")
            .font(Typeface.hind(15, .medium)).foregroundStyle(SpareBirdsColor.ink2)
        TextField("6-digit code", text: $code)
            .keyboardType(.numberPad).textContentType(.oneTimeCode)
            .font(Typeface.slab(24)).tracking(6)
            .multilineTextAlignment(.center)
            .inputBox()
            .frame(minHeight: 54)
            .focused($codeFocused)
            .padding(.top, 10)
            .accessibilityLabel("One-time code")
            .onChange(of: code) { _, v in
                let d = String(v.filter(\.isNumber).prefix(6))
                if d != v { code = d }
                if d.count == 6 { Task { await verify() } }
            }
        Button {
            Task { await verify() }
        } label: {
            if busy { ProgressView().tint(.white) } else { Text("Verify and continue") }
        }
        .buttonStyle(.primaryFull)
        .disabled(code.count != 6 || busy)
        .padding(.top, 12)
        HStack {
            Button("Change number") { codeSent = false; code = ""; error = nil }
                .font(Typeface.hind(14, .semibold)).foregroundStyle(SpareBirdsColor.board).minTouchTarget()
            Spacer()
            Button("Resend code") { Task { await send() } }
                .font(Typeface.hind(14, .semibold)).foregroundStyle(SpareBirdsColor.board).minTouchTarget()
        }
        .padding(.top, 4)
        .onAppear { codeFocused = true }
    }

    // MARK: Actions

    private func send() async {
        guard let service = model.service else { error = AppError.notConfigured.message; return }
        busy = true; error = nil
        defer { busy = false }
        do {
            let meta = SignUpMetadata(
                displayName: isBusiness ? nil : name.trimmingCharacters(in: .whitespaces),
                isBusiness: isBusiness,
                businessName: isBusiness ? businessName.trimmingCharacters(in: .whitespaces) : nil)
            try await service.sendOTP(phone: phoneE164, metadata: meta)
            codeSent = true
        } catch {
            self.error = AppError.from(error).message
        }
    }

    private func verify() async {
        guard let service = model.service, code.count == 6, !busy else { return }
        busy = true; error = nil
        defer { busy = false }
        do {
            try await service.verifyOTP(phone: phoneE164, code: code)
            await model.didSignIn()
        } catch {
            self.error = AppError.from(error).message
            code = ""
        }
    }

    private func google() async {
        guard let service = model.service, let config = model.config else { error = AppError.notConfigured.message; return }
        busy = true; error = nil
        defer { busy = false }
        do {
            let t = try await GoogleSignInHelper.signIn(config: config)
            try await service.signIn(provider: .google, idToken: t.idToken, accessToken: t.accessToken, nonce: nil)
            await model.didSignIn()
        } catch let e as AppError {
            error = e.message
        } catch {
            if (error as NSError).code == -5 { return } // user cancelled (kGIDSignInErrorCodeCanceled)
            self.error = AppError.from(error).message
        }
    }

    private func apple(_ result: Result<ASAuthorization, Error>) async {
        guard let service = model.service else { error = AppError.notConfigured.message; return }
        switch result {
        case .failure(let e):
            if (e as? ASAuthorizationError)?.code == .canceled { return }
            error = "Apple sign-in didn't finish. Please try again."
        case .success(let auth):
            guard let cred = auth.credential as? ASAuthorizationAppleIDCredential,
                  let tokenData = cred.identityToken, let token = String(data: tokenData, encoding: .utf8)
            else { error = AppError.unknown.message; return }
            busy = true; error = nil
            defer { busy = false }
            do {
                try await service.signIn(provider: .apple, idToken: token, accessToken: nil, nonce: appleNonce)
                // Apple shares the name only on first sign-in; keep it as the display name.
                if let full = cred.fullName {
                    let n = PersonNameComponentsFormatter().string(from: full).trimmingCharacters(in: .whitespaces)
                    if !n.isEmpty, var p = try? await service.myProfile(), p.displayName == "New member" {
                        p.displayName = n
                        try? await service.updateProfile(p)
                    }
                }
                await model.didSignIn()
            } catch {
                self.error = AppError.from(error).message
            }
        }
    }
}
