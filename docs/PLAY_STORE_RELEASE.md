# Sphora — Google Play Store Release & Deployment Guide

## 1. App Configuration
- **App Name**: `Sphora` (`app/src/main/res/values/strings.xml`)
- **Application ID**: `com.aistudio.socialsphere.xmktqv` (`app/build.gradle.kts`)
- **Min SDK / Target SDK / Compile SDK**: `24` / `36` / `36`
- **Deep Link Scheme**: `socialsphere://app/...` (`/admin`, `/profile/{uid}`, `/reel/{reelId}`)
- **Media Access**: Zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`) — no broad `READ_MEDIA_*` or `READ_EXTERNAL_STORAGE` permissions.

---

## 2. Release Signing & Build Workflow
`app/build.gradle.kts` reads release upload keystore credentials from environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) with key alias `upload`. **Never commit `.jks`/`.keystore` files or passwords into version control.**

### Generate an Upload Keystore (if creating a new one)
```bash
keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

### Build Signed Android App Bundle (`.aab`) & Release APK
```bash
export KEYSTORE_PATH="/secure/path/my-upload-key.jks"
export STORE_PASSWORD="<your-store-password>"
export KEY_PASSWORD="<your-key-password>"

# 1. Verify compilation & tests
./gradlew :app:testDebugUnitTest

# 2. Generate Play Store Android App Bundle
./gradlew :app:bundleRelease
# Output: app/build/outputs/bundle/release/app-release.aab

# 3. Generate signed Release APK
./gradlew :app:assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

---

## 3. Firebase Backend Checklist
1. **Provisioned Automatically**:
   - Cloud Firestore (`ai-studio-android-socialsp-d3f795f1-4e47-421d-8c87-58e464a85184`)
   - Hardened `firestore.rules` (deployed & emulator-tested)
   - Google Sign-In via Firebase Auth & Jetpack `CredentialManager`
2. **Optional Console / Backend Additions (Outside AI Studio Auto-Provisioning)**:
   - Register the release upload key's SHA-1 & SHA-256 fingerprints in Firebase Console -> Project Settings -> Android App before distributing via Play Store.
   - Add Firebase Storage + Cloud Functions if you want cross-device remote video/image CDN uploads (media picked on-device is currently processed, compressed, thumbnailed, and persisted locally under `filesDir/media` when Firebase Storage is not attached).
   - Add Firebase Cloud Messaging (FCM) server trigger if background push delivery while the app is closed is needed (in-app real-time notifications + Android `POST_NOTIFICATIONS` permission flow are already wired).

---

## 4. Play Console Store Listing & Compliance
- **Title**: `Sphora` (6/30 chars)
- **Short Description**: `Connect, create reels, share 24h stories, and message friends in real time.`
- **Bundled Visual Assets**:
  - Custom Adaptive Launcher Icon (`mipmap-anydpi-v26/ic_launcher.xml` + `drawable/ic_launcher_art.png` + all legacy density PNGs)
  - Promotional Feature Graphic (`app/src/main/res/drawable/img_feature_graphic.jpg`)
- **In-App Release Center**: Authorized admins can open `/admin` -> **Download Center** to export the build script, privacy policy, Data Safety declaration, store listing guide, feature graphic, and icon master directly via `FileProvider`.
