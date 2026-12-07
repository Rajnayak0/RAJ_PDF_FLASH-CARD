# Changelog

All notable changes to **RAJ PDF Flashcards** (`com.raj.pdfflashcards`) are documented in this file.

## [v1.0.0] - 2026-12-06

### Added
- **Automatic PDF-to-Flashcard Conversion:** Converts every PDF page into an individual flashcard in exact page order while preserving formulas, diagrams, tables, charts, handwritten notes, and aspect ratio.
- **Smart Embedded Image Extraction & Cropping:** Extracts sub-page diagrams/photos as standalone image flashcards (automatically skipping full-page scan/slide duplicates and repeated watermarks) plus manual diagram cropping and direct multi-image import.
- **Offline Scanned PDF OCR:** Extracts selectable PDF text via PDFBox-Android and runs offline ML Kit Latin OCR on image-only/scanned pages.
- **Intelligent Spaced Repetition (FSRS-4.5 & SM-2):** Full scheduling with Again/Hard/Good/Easy ratings, interval previews, configurable swipe gestures, undo, and **Repeat Control** for extra same-session repetitions.
- **Deadline-Based Study Planner:** Computes daily new cards and revisions from your exam target date, flags at-risk deadlines honestly, and provides a dedicated **My Daily Plan** screen.
- **Deck Management:** Add PDFs/images directly to existing decks, delete single cards or multi-select batch-delete cards, manage tags & importance levels, and archive/restore/export decks.
- **Daily Reminders & Motion Sensor Session:** `AlarmManager` + `WorkManager` reminders with sound, vibration, snooze, boot rescheduling, and an optional user-started foreground accelerometer Motion Reminder session.
- **Analytics, Streaks & Offline Backups:** GitHub-style contribution heatmap, custom Canvas charts, monthly deadline calendar, achievements, and full local ZIP backup/restore + CSV/JSON export.
- **Custom Brain + RAJ App Logo:** Adaptive and legacy mipmap launcher icons featuring a purple-blue-cyan brain emblem with `RAJ` wordmark.
