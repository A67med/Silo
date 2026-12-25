# Silo

**Your Thoughts, In One Place.**

![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)

Silo is a privacy-focused, offline-first native Android notes application built with Kotlin and Jetpack Compose. It combines a structured block-based editor, nested folder and tag organization, instantaneous local full-text search, and verifiable local backup and export — with zero accounts, zero analytics, and zero network permissions.

---

## Screenshots

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/silo-home.png" alt="Silo Home Screen in Obsidian Dark" width="210" />
      <br />
      <sub><strong>Notes Overview</strong> — Masonry grid with pinned notes, bilingual previews, folders, and tags</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/silo-editor.png" alt="Silo Block-Based Editor" width="210" />
      <br />
      <sub><strong>Block Editor</strong> — Headings, bold spans, checklists, dividers, quotes, and IME toolbar</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/silo-folders.png" alt="Silo Folders and Tags" width="210" />
      <br />
      <sub><strong>Folders &amp; Tags</strong> — Nested folder hierarchy with custom icons, accents, and tag counts</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/silo-settings-light.png" alt="Silo Settings in Warm Paper Light" width="210" />
      <br />
      <sub><strong>Settings (Warm Paper)</strong> — Curated themes, EN/AR localization, and local backups</sub>
    </td>
  </tr>
</table>

---

## Features

### Block-Based Rich-Text Editor
- **Block Types**: Heading 1, Heading 2, Heading 3, Body, Caption, Checklist, Bullet List, auto-numbered Numbered List, Quote, Divider, and Image blocks.
- **Inline Formatting**: Bold, Italic, Underline, Strikethrough, and Inline Code rendered with 1:1 offset preservation across edits, splits, and merges.
- **Natural Editing Ergonomics**: Pressing Enter splits text and inline spans cleanly (continuing lists or exiting empty list items to body text), Backspace converts special blocks to body text before merging across blocks, multi-line paste parses Markdown prefixes, and blocks can be reordered up or down.
- **Undo & Redo**: Coalescing history stack separating rapid keystrokes from structural edits.
- **Auto-Save & Crash Recovery**: 400 ms debounced auto-save, immediate saves on structural changes, lifecycle flush on `ON_PAUSE`/`ON_STOP`, and an atomic local draft journal (`SessionDraftStore`) to recover unfinished sessions.

### Organization & Navigation
- **Nested Folders**: Multi-level folder hierarchy with cycle prevention, custom accent swatches, selectable icons, and non-destructive deletion choices (move notes to parent, another folder, or Unfiled).
- **Tags**: Create, rename, color, delete, and assign multiple tags per note.
- **Pinning, Favorites, Archive & Trash**: Pin working notes to the top, star timeless reference notes as Favorites, archive completed notes, and recover or permanently clear deleted notes from Trash.
- **Layouts**: Switch between a staggered **Masonry Grid** and a compact **List** view.

### Local Full-Text Search
- Instant local search across note titles, block content, tags, and folder names powered by a transactionally synchronized Room **FTS4** index with a bilingual substring fallback for English and Arabic queries.
- Highlighted match snippets, recent search history, and filters for note status, folder subtrees, and tags.

### Media, Export & Local Backups
- **Image Attachments**: Imported through Android Photo Picker (`PickVisualMedia`) into app-private UUID storage with downsampled thumbnails, editable captions, full-screen pinch-to-zoom viewing, and reference-checked orphan cleanup.
- **Export**: Export individual notes via Storage Access Framework (SAF) as **Markdown (`.md`)**, **Plain Text (`.txt`)**, or a **Note Bundle (`.zip`)** containing `note.md` and attached images.
- **Backup & Restore**: Create versioned full local `.zip` archives with SHA-256 manifest checksums, validated before restoring via non-destructive **Merge** or confirmed **Replace**.

### Themes & Bilingual Localization
- **Three Curated Themes**: **Obsidian Dark** (default), **Warm Paper Light**, and **Midnight Slate** driven by centralized design tokens.
- **English & Arabic**: Complete UI localization with in-app language switching (`System default`, `English`, `العربية`), full RTL/LTR layout mirroring, and per-block Unicode bidirectional text detection for mixed-language notes.

---

## Technical Overview

| Layer | Implementation |
| --- | --- |
| Language & UI | Kotlin 2.5, Jetpack Compose (BOM `2026.12.00`), Material 3 foundation + custom `SiloTheme` tokens |
| Architecture | Single-module Clean Architecture + MVVM with unidirectional `StateFlow` |
| Dependency Injection | Hilt + KSP |
| Persistence & Search | Room 2.8 (normalized relational schema, exported schemas, `@Fts4` full-text search) |
| Async & Preferences | Kotlin Coroutines & Flow, Jetpack DataStore (Preferences) |
| Serialization | Kotlinx Serialization (versioned `BlockPayload` JSON & backup manifests) |
| Image Loading | Coil 3 (`coil-compose`) |
| Android SDK | `minSdk = 26` (Android 8.0), `targetSdk = 36`, `compileSdk = 37.2` |

### Architecture & Repository Structure

```text
Silo/
├── app/
│   ├── schemas/                # Exported Room database schemas
│   └── src/
│       ├── main/java/app/silo/notes/
│       │   ├── core/           # Bidi direction detection, formatters, folder hierarchy validator
│       │   ├── data/
│       │   │   ├── dao/        # Transactional Room & FTS4 queries
│       │   │   ├── database/   # SiloDatabase & migration registry
│       │   │   ├── entities/   # Normalized Note, Folder, Tag, NoteBlock, ImageAttachment, FTS4 entities
│       │   │   ├── local/      # AttachmentStorageManager, Preferences, SessionDraftStore, BackupAndExportManager
│       │   │   └── repositories/ # SiloNotesRepository (transactional persistence & FTS sync)
│       │   ├── di/             # Hilt SingletonComponent module
│       │   ├── domain/
│       │   │   ├── model/      # Immutable domain models & InlineSpanOps
│       │   │   └── repository/ # Repository interfaces
│       │   └── ui/
│       │       ├── components/ # Brand mark, note cards, organization sheets & dialogs
│       │       ├── editor/     # Pure EditorStateReducer, UndoHistory, IME toolbar, NoteEditorScreen
│       │       ├── navigation/ # Animated capsule bottom navigation & NavHost
│       │       ├── screens/    # Home, Folders, Search, and Settings screens & ViewModels
│       │       └── theme/      # Centralized SiloTokens & animated SiloTheme
│       ├── test/               # JVM unit tests & Robolectric Room/FTS/backup integration tests
│       └── androidTest/        # Jetpack Compose UI & RTL instrumentation tests
├── docs/screenshots/           # Verified emulator screenshots
├── gradle/                     # Version catalog (libs.versions.toml) & Gradle wrapper
└── build.gradle.kts
```

---

## Installation & Development

### Prerequisites
- **JDK 21** (required for Gradle and Kotlin compilation)
- **Android Studio** (or Android SDK command-line tools with SDK Platform `37.2` and Build Tools `36.0.0`)

### Setup & Build Commands

```bash
# 1. Clone the repository
git clone https://github.com/A67med/Silo.git
cd Silo

# 2. Open in Android Studio, or configure local.properties with your Android SDK path:
#    sdk.dir=/path/to/Android/Sdk

# 3. Build the debug APK
./gradlew assembleDebug

# 4. Run JVM unit and Robolectric integration tests
./gradlew test

# 5. Run Android Lint static analysis
./gradlew lint

# 6. Run Jetpack Compose UI tests on a connected Android device or emulator
./gradlew connectedDebugAndroidTest
```

On Windows PowerShell, use `.\gradlew.bat` in place of `./gradlew`.

---

## Privacy & Security

- **100% Offline-First**: Silo declares **zero** network, internet, analytics, or telemetry permissions in [AndroidManifest.xml](app/src/main/AndroidManifest.xml).
- **Local Data Ownership**: All notes, metadata, thumbnails, and imported images reside exclusively inside app-private local storage (`silo_notes.db` and `filesDir/attachments/`).
- **Least-Privilege Media & Export**: Images are imported using the system Photo Picker (`PickVisualMedia`) without requesting broad storage permissions; exports and backups use Android's Storage Access Framework (SAF).
- **Storage Security Note**: Notes are protected by Android's application sandbox and OS-level device encryption; Silo does **not** currently implement application-level database encryption at rest (e.g., SQLCipher).

---

## Project Information

- **Application ID**: `app.silo.notes`
- **Version**: `1.0.0` (`versionCode = 1`)
- **Minimum SDK**: API 26 (Android 8.0)
- **Target SDK**: API 36

### Contributing

Bug reports, focused improvements, and pull requests are welcome. Before opening a PR, please ensure `./gradlew assembleDebug test lint` passes cleanly and avoid introducing external network dependencies or tracking SDKs.
