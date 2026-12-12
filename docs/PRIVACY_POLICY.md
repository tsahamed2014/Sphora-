# Sphora Privacy Policy

Effective Date: December 11, 2026

Sphora ("we", "our", or "us") respects your privacy and protects your personal information.

## 1. Information We Collect
- **Account & Authentication Data**: Firebase UID, Google Sign-In email/display name or Mobile Number (E.164 verified via SMS OTP), and local saved-account display metadata (when enabled by the user on-device).
- **Creator Profile Data**: Public `@username`, display name, bio, location, and avatar/cover imagery chosen by the user.
- **User Content & Social Activity**: Posts, Reels, 24-hour Stories, comments, reactions, bookmarks, follows, and direct messages.

## 2. How We Use Information
- To authenticate your session securely via Firebase Authentication, Jetpack Credential Manager, and Phone OTP.
- To power real-time feeds, Reels, 24-hour Stories, messaging, notifications, and moderation safety workflows.
- To enforce community guidelines and respond to user-submitted moderation reports.

## 3. Data Security & Isolation
- All Firestore collections enforce zero-trust security rules with user ownership checks.
- Personal email addresses, mobile phone numbers, and notification preferences are isolated in `/users/{uid}/private/info` and are not exposed on public profiles.
- Media picking uses the zero-permission Android Photo Picker (`PickVisualMedia`); no broad external storage or SMS-reading permissions are requested.

## 4. Account Deletion & Data Rights
- Users can permanently delete their profile, `@username` claim, authored posts/reels/bookmarks, local saved-account entry, and Firebase Authentication account directly inside **Profile -> Delete Account**.
