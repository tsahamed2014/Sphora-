# Google Play Data Safety Declaration Checklist — Sphora

- **Collects or shares required user data**: Yes (Account info & User-generated content)
- **Encrypted in transit**: Yes (HTTPS / TLS via Firebase Auth & Cloud Firestore SDKs)
- **In-app account & data deletion provided**: Yes (**Profile -> Delete Account** permanently removes profile, username reservation, authored posts/reels, bookmarks, saved local entry, and Firebase Auth account)
- **Broad Storage / SMS permissions requested**: No (uses zero-permission Android Photo Picker `PickVisualMedia` and Play-compliant Firebase Phone Auth without `READ_SMS`/`RECEIVE_SMS`)

## Data Types Mapping
1. **Personal Info** -> Name, Email Address, Phone Number, User IDs (`Firebase UID`)
   - Purpose: Account management, Authentication, App functionality
   - Collected: Yes | Shared: No | Ephemeral: No | User-deletable: Yes
2. **Photos & Videos** -> User-selected post, reel, story, and chat media
   - Purpose: App functionality
   - Access model: Zero-permission Android Photo Picker (`PickVisualMedia`)
3. **Messages** -> 1:1 Direct Messages & Story Replies
   - Purpose: App functionality
4. **App Activity & Interactions** -> Likes, reactions, comments, story views, bookmarks, reports
   - Purpose: App functionality, Safety & Abuse Moderation
