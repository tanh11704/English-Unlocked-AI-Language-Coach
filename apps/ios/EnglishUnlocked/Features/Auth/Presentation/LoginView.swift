import SwiftUI

struct LoginView: View {
  @State var model: LoginViewModel
  @State private var showsPassword = false
  @FocusState private var focused: Field?

  private enum Field { case email, password }

  var body: some View {
    VStack(spacing: 0) {
      DebugBanner()
      ScrollView {
        VStack(alignment: .leading, spacing: DesignTokens.Spacing.md) {
          Text("login.title")
            .font(DesignTokens.Typography.title)
            .foregroundStyle(DesignTokens.Color.foreground)
            .accessibilityAddTraits(.isHeader)

          if let message = model.message {
            Text(message.key)
              .font(DesignTokens.Typography.callout)
              .foregroundStyle(DesignTokens.Color.foreground)
              .padding(DesignTokens.Spacing.sm)
              .frame(maxWidth: .infinity, alignment: .leading)
              .background(DesignTokens.Color.surface, in: .rect(cornerRadius: 8))
              .overlay(RoundedRectangle(cornerRadius: 8).stroke(DesignTokens.Color.inputBorder))
              .accessibilityAddTraits(.isStaticText)
          }

          field("login.email") {
            TextField("", text: $model.email)
              .accessibilityLabel(Text("login.email"))
              .textContentType(.username)
              .keyboardType(.emailAddress)
              .textInputAutocapitalization(.never)
              .autocorrectionDisabled()
              .focused($focused, equals: .email)
              .submitLabel(.next)
              .onSubmit { focused = .password }
          }

          field("login.password") {
            HStack {
              Group {
                if showsPassword {
                  TextField("", text: $model.password)
                } else {
                  SecureField("", text: $model.password)
                }
              }
              .accessibilityLabel(Text("login.password"))
              .textContentType(.password)
              .textInputAutocapitalization(.never)
              .autocorrectionDisabled()
              .focused($focused, equals: .password)
              .submitLabel(.go)
              .onSubmit(submit)

              Button {
                showsPassword.toggle()
              } label: {
                Image(systemName: showsPassword ? "eye.slash" : "eye")
              }
              .accessibilityLabel(showsPassword ? "login.hidePassword" : "login.showPassword")
            }
          }

          Button(action: submit) {
            Group {
              if model.isSubmitting {
                ProgressView()
              } else {
                Text("login.submit")
              }
            }
            .font(DesignTokens.Typography.headline)
            .frame(maxWidth: .infinity, minHeight: 44)
          }
          .buttonStyle(.borderedProminent)
          .disabled(!model.canSubmit)
        }
        .padding(DesignTokens.Spacing.lg)
      }
    }
    .background(DesignTokens.Color.background)
    // Đọc ngay thông báo có sẵn, ví dụ "Phiên đăng nhập đã hết hạn".
    .onAppear(perform: announceMessage)
    .onChange(of: model.messageVersion) { _, _ in announceMessage() }
  }

  private func field<Content: View>(
    _ label: LocalizedStringKey, @ViewBuilder content: () -> Content
  ) -> some View {
    VStack(alignment: .leading, spacing: DesignTokens.Spacing.xs) {
      Text(label)
        .font(DesignTokens.Typography.callout)
        .foregroundStyle(DesignTokens.Color.mutedForeground)
        .accessibilityHidden(true)  // Ô nhập tự mang nhãn này; nút con mắt giữ nhãn riêng.
      content()
        .font(DesignTokens.Typography.body)
        .padding(DesignTokens.Spacing.sm)
        .background(DesignTokens.Color.surface, in: .rect(cornerRadius: 8))
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(DesignTokens.Color.inputBorder))
    }
  }

  private func announceMessage() {
    guard let message = model.message else { return }
    AccessibilityNotification.Announcement(message.key.text).post()
  }

  private func submit() {
    guard model.canSubmit else { return }
    Task { await model.submit() }
  }
}

extension LoginMessage {
  var key: LocalizedKey {
    switch self {
    case .invalidCredentials: LocalizedKey("login.invalidCredentials")
    case .sessionExpired: LocalizedKey("errors.sessionExpired")
    case .offline: LocalizedKey("errors.offline")
    case .network: LocalizedKey("errors.network")
    case .generic: LocalizedKey("errors.generic")
    }
  }
}
