# RAJ PDF Flashcards (`RAJ_PDF_FLASHCARDS`)

> **Turn Every Page Into Knowledge. Remember Everything.**

[![Android](https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-37C98B?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7657F6?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2B%20Material%203-3887FF)](https://developer.android.com/compose)
[![Offline First](https://img.shields.io/badge/Privacy-100%25%20Offline%20%26%20Local-20C8D7)](#privacy--offline-first)
[![License: MIT](https://img.shields.io/badge/License-MIT-FFC94A.svg)](LICENSE)

**RAJ PDF Flashcards** is an intelligent, colourful, and feature-rich Android flashcard application designed to help you memorize almost anything using PDFs, images, and smart spaced repetition. Simply create a PDF containing the information you want to learn using any AI tool, import it into the app, and automatically convert every PDF page into an individual flashcard while preserving its original text, images, diagrams, tables, and formulas. Set your target memorization date, organize cards using tags and importance levels, and let the intelligent study algorithm create daily revision plans, prioritize difficult and forgotten cards, and remind you when it's time to study. Review cards repeatedly, track your learning sessions, monitor your progress, build daily study streaks, and keep revising until you master the content. Whether you're preparing for **GATE, NEET, JEE Main, UPSC, SSC, Banking, Railway, or other government exams**, studying history and current affairs, learning a new language, memorizing vocabulary, formulas, dates, definitions, facts, or developing any new skill, RAJ_PDF_FLASHCARDS helps turn your study material into a structured memorization system. It also supports image flashcards, custom tags, important-card revision, daily reminders, study analytics, and local backup and restore functionality so you can protect and recover your learning data. **Create your own study material with AI, import it, revise it every day, and keep learning until you remember it. Your PDFs. Your Goals. Your Memory.**

---

## Download & Releases

Get the installable Android APK directly from the **[Releases](https://github.com/Rajnayak0/RAJ_PDF_FLASH-CARD/releases)** page:

1. Open **[Releases](https://github.com/Rajnayak0/RAJ_PDF_FLASH-CARD/releases)** and download `app-debug.apk` from the latest release (`v1.0.0`).
2. On your Android phone (`Android 8.0+`), tap the APK and allow **Install unknown apps** when prompted.
3. Or install via ADB:
   ```bash
   adb install -r app-debug.apk
   ```

> **Releasing Future Versions:** Tag any commit with `v1.1.0`, `v1.2.0`, etc. (`git tag v1.1.0 && git push origin v1.1.0`) and the included [GitHub Actions Release Workflow](.github/workflows/release.yml) automatically runs unit tests, builds the APK, and attaches it to a new GitHub Release.

---

## Key Features

| Area | Capabilities |
| :--- | :--- |
| **PDF-to-Flashcard Engine** | Converts every PDF page into an individual flashcard in exact page order (`1..N`), preserving formulas, diagrams, tables, charts, and handwritten notes. Retains the original PDF for on-demand high-resolution zooming. |
| **Smart Image Extraction & Cropping** | Extracts sub-page diagrams/figures into separate image flashcards while automatically skipping full-page scan/slide duplicates and repeated watermarks. Includes interactive **Crop Diagram -> Image Card** and direct multi-image import. |
| **Offline OCR** | Extracts selectable text via **PDFBox-Android** and optionally runs bundled **ML Kit Text Recognition** completely offline on scanned pages (badged separately from PDF text). |
| **Spaced Repetition (FSRS & SM-2)** | Dual scheduling engine with **Again / Hard / Good / Easy** ratings, next-interval previews, customizable swipe gestures, Undo, and **Repeat Control** (schedule 1, 2, 3, 5, or custom extra repetitions in the active session). |
| **Target-Date Study Planner** | Dynamically computes daily new cards and revisions from your exam deadline, warns honestly when workload exceeds capacity (`AT RISK` / `FALLING BEHIND`), and offers a dedicated **My Daily Plan** screen. |
| **Deck & Card Management** | Add PDFs or images into existing decks, delete single cards or multi-select batch-delete cards, assign color-coded tags, 4 importance levels, personal notes, bookmarks, and formula collections. |
| **10 Study Modes & Focus Timer** | Normal, Important, Overdue, Difficult, Image Revision, PDF Page Revision, Formula Revision, Custom Tag, Target-Date, and Random Revision + built-in **Pomodoro Focus Timer**. |
| **Reminders & Motion Nudge** | `AlarmManager` + `WorkManager` daily reminders (sound, vibration, snooze, `STUDY NOW` deep-link, boot reschedule) + optional user-started foreground **Motion Reminder** session using the accelerometer with sensitivity & cooldown controls. |
| **Analytics & Local Backups** | GitHub-style activity heatmap, custom Compose Canvas charts, monthly schedule calendar, achievements, and full offline **ZIP Backup/Restore** (including PDFs & images) + CSV/JSON export. |

---

## Tech Stack & Architecture

- **Language:** Kotlin `2.3.20` (JDK 17)
- **UI:** Jetpack Compose + Material 3 (Light, Dark, System + 4 vibrant colour themes + accessibility font scaling)
- **Architecture:** MVVM + Repository + Room (`12` entities with transactional updates) + Jetpack DataStore
- **PDF & OCR:** Android `PdfRenderer` + `com.tom-roush:pdfbox-android:2.0.27.0` + `com.google.mlkit:text-recognition:16.0.1`
- **Background & Scheduling:** `AlarmManager`, `WorkManager`, `BroadcastReceiver` (boot rescheduling), Foreground Service (`specialUse` for user-started motion session)
- **Min SDK:** Android 8.0 (API 26) • **Target / Compile SDK:** API 36

---

## Privacy & Offline-First

- Works **100% offline** — no login, no account, no cloud server, no ads, no analytics trackers.
- Does **not** request `INTERNET`, `CAMERA`, `MICROPHONE`, `CONTACTS`, or `LOCATION` permissions.
- All PDFs, extracted images, notes, and study history stay in app-private storage on your device.

---

## Building From Source

```bash
git clone https://github.com/Rajnayak0/RAJ_PDF_FLASH-CARD.git
cd RAJ_PDF_FLASH-CARD

# Run JVM unit tests
./gradlew testDebugUnitTest

# Build installable Debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

See [CHANGELOG.md](CHANGELOG.md) for version history..
