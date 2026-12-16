# Cadence

**Cadence** is an Android deep-work, milestone, and daily rhythm tracker engineered for demanding multi-domain schedules—combining a 10-hour daily non-negotiable engineering commitment with customizable day windows, evolving sub-milestones, and weekly analytics.

---

## Core Capabilities

### 1. Daily Execution Cockpit (`Today`)
- **Pre-Seeded 10h+ Core Routine**: Ready out of the box with **DSA Daily (3–4h)**, **System Design (1h)**, **Java / Spring Boot (1–2h)**, **Python / Coding ML (1h)**, **Open Source (2–3h)**, **Development (2h)**, and **Memory Mastery (flexible rest-of-day)**—every block is editable, archivable, or extensible.
- **Live Focus Stopwatch & Quick Logging**: Start/stop a real-time stopwatch persisted in the cloud (survives app restarts) or log time in one tap (`+15m`, `+30m`, `+1h`, or custom `±` adjustments).
- **Custom Day Start & End Window**: Set when your day begins and ends (including late-night schedules that cross midnight), adjust your daily non-negotiable target, and track real-time pacing (`ON PACE`, `PUSH REQUIRED`, or `NON-NEGOTIABLE COMPLETE`).
- **Inline Expandable Sub-Milestones**: Expand any daily focus block to check off concrete tasks or add new sub-milestones mid-session.
- **Daily Reflection & Memory Log**: Capture end-of-day takeaways, recall drills, and a 1–5 focus score.

### 2. Weekly Analytics & Consistency (`Weekly`)
- **7-Day Cadence Bar Chart**: Custom Jetpack Compose `Canvas` chart displaying daily logged hours against your dashed non-negotiable threshold line. Tap any day bar to inspect its notes and jump directly to that day's log.
- **Streaks & Goal Attainment**: Tracks consecutive non-negotiable days hit, weekly total hours vs. target, and domain time balance (`Career`, `Research`, `Academic`, `Life`).
- **Per-Track Weekly Breakdown**: Compares actual weekly hours against each track's weekly target range.

### 3. Evolving Roadmap (`Milestones`)
- **Multi-Domain Growth**: Organize and expand tracks across **Career & Engineering**, **Academic**, **Research & ML**, and **Life & Memory**.
- **Rich Sub-Milestones**: Attach notes, priority levels (`High`, `Medium`, `Low`), and optional target dates to any track, with domain filtering and completion toggles.

---

## Architecture & Tech Stack

| Layer | Technology |
| --- | --- |
| **UI & Design System** | Kotlin, Jetpack Compose, Material Design 3, custom `Canvas` charts, adaptive `NavigationBar` / `NavigationRail` |
| **Typography** | Local bundled Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`) |
| **State & Concurrency** | MVVM (`CadenceViewModel`), Kotlin Coroutines, `StateFlow`, `collectAsStateWithLifecycle` |
| **Authentication** | Firebase Auth with Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` & silent `GetGoogleIdOption`) |
| **Cloud Persistence** | Cloud Firestore (named database) with real-time `.snapshots()` flows and transactional daily log aggregation |
| **Security** | Zero-trust `firestore.rules` with per-user path isolation (`/users/{userId}/...`), strict field/type/size validation, and immutable timestamps |

### Firestore Data Model

```text
/users/{userId}                         # UserScheduleProfile (day window, daily target, live timer state)
  ├── /tracks/{trackId}                 # FocusTrack (title, domain, min/max minutes, accent, sortOrder)
  ├── /milestones/{milestoneId}         # Milestone (parent trackId, priority, notes, completed, targetDateKey)
  └── /dailyLogs/{yyyy-MM-dd}           # DailyLog (totalMinutes, trackMinutes map, reflectionNote, focusRating)
```

---

## Automated APK Builds (GitHub Releases)

This repository includes `.github/workflows/android-release.yml`, which runs automatically on every push, pull request, or manual dispatch via **Actions → Android Build & Release → Run workflow**:

> **Important for Google Sign-In on GitHub-built APKs:**
> Because AI Studio hides `debug.keystore` / `debug.keystore.base64` from GitHub syncs, a CI build without `DEBUG_KEYSTORE_BASE64` generates a fresh temporary keystore whose SHA-1 is **not** registered in Firebase—causing Google Sign-In to cancel right after selecting an account.
>
> You have two ways to get working Google Sign-In:
> - **Fastest (Zero Firebase setup):** Generate/download the APK directly from AI Studio's **Settings** menu (already signed with the pre-registered SHA-1 `2E:98:5C:66:53:7F:C5:A3:44:B0:52:6A:AC:4F:10:FE:26:03:7B:99`).
> - **Permanent GitHub Releases setup (one-time):**
>   1. Add **`GOOGLE_SERVICES_JSON`** under **Settings → Secrets and variables → Actions** with the contents of `app/google-services.json`.
>   2. Create one persistent keystore locally and base64-encode it into a **`DEBUG_KEYSTORE_BASE64`** secret:
>      ```bash
>      keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
>      keytool -list -v -keystore debug.keystore -alias androiddebugkey -storepass android -keypass android | grep -E 'SHA1:|SHA256:'
>      base64 -w 0 debug.keystore   # macOS: base64 -i debug.keystore | tr -d '\n'
>      ```
>   3. Add that `SHA1` and `SHA256` in **Firebase Console → Project settings → Your apps (`com.aistudio.cadence.xkqmpw`) → Add fingerprint** (and keep your `GOOGLE_SERVICES_JSON` secret updated).

1. Restores `app/google-services.json` and `debug.keystore`.
2. Runs Robolectric unit and Compose UI tests (`./gradlew :app:testDebugUnitTest`).
3. Builds an installable APK (`Cadence-<version>-debug.apk`). When `DEBUG_KEYSTORE_BASE64` is registered in Firebase, Google Sign-In and Firestore work immediately on physical devices.
4. Publishes the APK and its signing SHA-1/SHA-256 summary under **GitHub → Releases** (and uploads it as a workflow artifact).

### Optional: Publishing Signed Release Builds via CI
To also attach a release-signed APK (`app-release.apk`), add these GitHub Repository Secrets (**Settings → Secrets and variables → Actions**):
- `RELEASE_KEYSTORE_BASE64`: Base64-encoded `.jks` keystore (`base64 -w 0 my-upload-key.jks`)
- `STORE_PASSWORD`: Keystore password
- `KEY_PASSWORD`: Key password for the `upload` alias

> Note: Register your release keystore's SHA-1 and SHA-256 fingerprints in Firebase Console so Google Sign-In works on release builds.

---

## Local Development & Verification

### Prerequisites
- Android Studio (with JDK 21) or Gradle wrapper (`./gradlew`)
- Node.js + Firebase CLI (optional, for running Firestore security rule tests locally)

### Build & Test Commands

```bash
# Build installable debug APK
./gradlew :app:assembleDebug

# Run JVM & Robolectric Compose UI tests
./gradlew :app:testDebugUnitTest

# Verify Firestore security rules against local emulator (port 8085)
firebase emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

---

## Project Structure

```text
├── .github/workflows/
│   └── android-release.yml          # CI test, APK build & GitHub Release automation
├── app/src/main/java/com/example/
│   ├── MainActivity.kt              # Auth-gated root shell & adaptive navigation
│   ├── auth/GoogleAuthHelper.kt     # Credential Manager Google Sign-In & AuthScreen
│   ├── data/CadenceRepository.kt    # Firestore streams, seeding & transactional logging
│   ├── model/CadenceModels.kt       # Data classes & default 10h routine seed specs
│   ├── ui/components/               # Schedule, Track, Milestone & Reflection dialogs
│   ├── ui/screens/                  # TodayScreen, WeeklyScreen, MilestonesScreen
│   ├── ui/theme/                    # Color tokens, CadenceTypography & M3 Theme
│   ├── ui/viewmodel/                # CadenceViewModel & reactive UI state
│   └── util/                        # Date/window math & structured Firestore error handler
├── firebase-blueprint.json          # Schema intermediate representation
├── firestore.rules                  # Zero-trust per-user Firestore security rules
└── firestore.test.js                # Emulator test suite for security rules
```
