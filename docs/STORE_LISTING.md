# Sphora — Google Play Store Listing & Pre-Submission Checklist

- **App Name**: `Sphora`
- **Application ID**: `com.aistudio.socialsphere.xmktqv`
- **Version Code / Name**: `1` / `1.0`
- **Min SDK / Target SDK / Compile SDK**: `24` / `36` / `36`
- **Category**: Social

## Store Listing Copy
- **Short Description (<= 80 chars)**:
  `Connect, create reels, share 24h stories, and message friends in real time.`

- **Full Description**:
  Sphora brings creators and communities together in a fast, modern Android social experience.
  - **Home Feed & Carousels**: Publish text, multi-photo, and video posts with hashtags, categories, and sorting modes.
  - **Vertical Reels**: Full-screen short video feed with view counts, multi-reactions, bookmarks, and nested comments.
  - **24-Hour Stories**: Ephemeral photo/video stories with automatic expiry, reactions, viewer list, and direct DM replies.
  - **Real-Time Messaging**: 1:1 chat with media attachments, read receipts, online presence, block, and report controls.
  - **Privacy & Moderation**: Public/private account lock, Google & Mobile OTP sign-in with saved account switcher, and role-verified `/admin` moderation console.

## Visual Assets Included (`docs/assets/` & `app/src/main/res/`)
- Adaptive Launcher Icon Master: `docs/assets/ic_launcher_art.png` & `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- High-res Launcher PNG (xxxhdpi): `docs/assets/ic_launcher_xxxhdpi.png`
- Feature Graphic (16:9): `docs/assets/img_feature_graphic.jpg`

## Remaining Steps Before Play Console Submission
1. **Create & Back Up Upload Keystore**: Run `keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload` securely offline.
2. **Generate Signed Release Outputs**: Export `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`, then run `./gradlew :app:bundleRelease` (`app/build/outputs/bundle/release/app-release.aab`) and `./gradlew :app:assembleRelease` (`app/build/outputs/apk/release/app-release.apk`).
3. **Register Release Fingerprints in Firebase Console**: Add your upload key's SHA-1 & SHA-256 to Firebase Console -> Project Settings -> Android App, enable Phone Auth provider if needed, and download an updated `app/google-services.json` if fingerprints change.
4. **Configure Remote Media/Push (If Cross-Device Cloud Media Needed)**: Attach Firebase Storage & Cloud Functions if migrating local `filesDir/media` assets to remote CDN URLs and sending background FCM push notifications.
5. **Upload Store Assets in Play Console**: Provide 2-8 phone screenshots (e.g. 1080x1920), 512x512 high-res icon, 1024x500 feature graphic, Privacy Policy URL, and Data Safety declarations.
