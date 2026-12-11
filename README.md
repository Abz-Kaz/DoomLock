# DoomLock

**Digital Wellness & Focus Habits for Android**

DoomLock is an Android digital-wellness application built to help students cut distractions, enforce per-app daily time limits, run distraction-free focus sessions, and reflect on daily screen-time habits. It works offline-first with on-device SQLite and `SharedPreferences` persistence, and optionally syncs with an Express + PostgreSQL backend and Google Classroom.

---

## Key Features

- **Screen-Time Dashboard (`DashboardFragment`):** Tracks daily screen time against your daily goal, focus minutes today, active streak, weekly usage bar chart, top apps, and daily mood check-in prompt.
- **Per-App Time Limits (`LimitsFragment`, `AppLimitAdapter`):** Configure daily usage limits (in minutes) and toggle enforcement per app using Material `BottomSheetDialog`s (`DoomLockSheets`).
- **Focus Mode & App Shield (`FocusFragment`, `DoomLockAccessibilityService`, `BlockerActivity`):** Monitors foreground app transitions via Android's `AccessibilityService` (`TYPE_WINDOW_STATE_CHANGED`) and redirects restricted apps to a blocker screen during active Focus Mode sessions or when an app's daily limit is reached.
- **Reports & Mood Check-In (`ReportsFragment`, `MoodCheckInActivity`):** Review weekly usage/focus telemetry and log mood reflections.
- **Authentication & Google Classroom (`LoginActivity`, `DoomLockApiClient`):** Supports local registration/sign-in, Google Sign-In, and read-only Google Classroom course/coursework integration.
- **Offline-First Persistence (`DoomLockDatabaseHelper`, `DoomLockStore`):** Thread-safe singleton SQLite database (`doomlock.db`) and `SharedPreferences` store ensure auth, limits, focus sessions, mood check-ins, and daily usage logs work even when the remote backend is offline.

---

## Tech Stack

- **Language:** Java (Java 11 source/target compatibility)
- **Android SDK:** `minSdk 24`, `targetSdk 37`, `compileSdk 37`
- **UI:** AndroidX AppCompat, ConstraintLayout, Material Components (`1.12.0`), custom `View`s (`AuraBackgroundView`, `CircularLimitDialView`, `MoodShapeView`, `SparklineView`, `SpectrumBarView`, `WeeklyBarChartView`)
- **Auth & Services:** Google Play Services Auth (`21.3.0`), Android `AccessibilityService`, Usage Stats (`UsageHelper`)
- **Local Storage:** SQLite (`DoomLockDatabaseHelper`) & `SharedPreferences` (`DoomLockStore`)

---

## Project Structure

```text
app/src/main/java/com/example/madproject/
├── data/       # DoomLockApiClient, DoomLockDatabaseHelper (SQLite), DoomLockStore
├── model/      # AppLimitItem
├── service/    # DoomLockAccessibilityService (foreground app blocker)
├── ui/         # Activities, Fragments, Adapters, BottomSheets, and custom views
└── util/       # UsageHelper (Android UsageStats & formatting utilities)
```

---

## Setup & Running

1. **Clone the repository:**
   ```bash
   git clone https://github.com/Abz-Kaz/DoomLock.git
   cd DoomLock
   ```
2. **Open in Android Studio** and let Gradle sync.
3. *(Optional)* Configure `google_web_client_id` and `api_base_url` in `app/src/main/res/values/strings.xml` if connecting Google Sign-In or a local/remote backend.
4. **Build and run** on an emulator or physical Android device (API 24+):
   ```bash
   ./gradlew assembleDebug
   ```
5. **Grant Permissions in-app:** Allow **Usage Access** for screen-time tracking and enable **DoomLock App Shield** in Android Accessibility settings for app blocking.
