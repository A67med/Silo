# Silo

> **Your Thoughts, In One Place.**

**Silo** is a native, offline-first Android notes application engineered with Kotlin and Jetpack Compose. It pairs a calm, tactile visual identity with a structured block-based editor, deep folder and tag organization, instantaneous local full-text search, and verifiable local data ownership — with zero accounts, zero telemetry, and zero network permissions.

<p align="center">
  <img src="docs/screenshots/silo-home.png" alt="Silo Home Screen — Obsidian Dark" width="300" />
</p>

---

## Features

- **Structured Block-Based Editor**
  - Text & typography blocks: **Heading 1**, **Heading 2**, **Heading 3**, **Body**, and **Caption**.
  - Structured blocks: **Checklist**, **Bullet list**, **Numbered list** (auto-numbered), **Quote**, and **Divider**.
  - Media blocks: **Image** blocks imported via Android Photo Picker into app-private UUID storage with downsampled thumbnails, editable captions, and a pinch-to-zoom full-screen viewer.
  - Natural editing ergonomics: Enter splits blocks and inline formatting spans cleanly (continuing lists or exiting empty list items back to body text), Backspace converts special blocks to body text before merging across blocks, multi-line paste parses Markdown prefixes automatically, and a coalescing Undo/Redo engine tracks meaningful editing checkpoints.
  - Keyboard-aware formatting toolbar docked above the IME with inline **Bold**, **Italic**, **Underline**, **Strikethrough**, and **Inline Code**, block type switching, block insertion, and up/down block reordering.

- **Hierarchical Organization**
  - Nested folders with cycle-safe hierarchy validation, custom architectural accent swatches, and selectable folder icons.
  - Safe, non-destructive folder deletion (relocate notes to parent folder, another folder, or Unfiled).
  - Multi-tag creation, renaming, deletion, and filtering.
  - **Pinned** notes, **Favorites**, **Archive**, and **Trash** with restore and confirmed permanent deletion.
  - **Masonry Grid** and **Compact List** layout modes.

- **Instant Local Search**
  - Powered by a transactionally synchronized **Room FTS4** virtual table + bilingual substring fallback across note titles, block text, tags, and folder names.
  - Contextual result previews with highlighted matches, recent search history, and filters for note status, folder subtrees, and tags.

- **Three Curated Themes & Bilingual EN/AR Support**
  - **Obsidian Dark** (default), **Warm Paper Light**, and **Midnight Slate** backed by centralized design tokens.
  - Full **English** and **Arabic** UI localization with automatic LTR/RTL layout switching and per-block Unicode bidirectional text detection for mixed Arabic/English notes.

- **Reliability, Auto-Save & Local Data Ownership**
  - Debounced auto-save (400 ms), immediate persistence on structural changes, lifecycle flush on `ON_PAUSE`/`ON_STOP`, and an atomic crash-recovery draft journal.
  - Reference-checked attachment cleanup that removes physical image files only when no remaining block references exist.
  - Individual note export to **Markdown (`.md`)**, **Plain Text (`.txt`)**, or **Note Bundle (`.zip` with images)** via Android Storage Access Framework (SAF).
  - Full local **Backup & Restore (`.zip`)** with format versioning and SHA-256 checksum verification prior to non-destructive **Merge** or **Replace** restoration.

---

## Technology Stack

| Layer | Technology |
| --- | --- |
| Language & UI | Kotlin 2.5, Jetpack Compose, Material 3 foundation + custom `SiloTheme` design tokens |
| Architecture | Pragmatic Clean Architecture + MVVM with unidirectional `StateFlow` |
| Dependency Injection | Hilt + KSP |
| Persistence & Search | Room 2.8 (Normalized relational schema + `@Fts4` full-text search + exported schemas) |
| Preferences | Jetpack DataStore (Preferences) |
| Serialization | Kotlinx Serialization (versioned `BlockPayload` JSON & backup manifests) |
| Media | Android Photo Picker (`PickVisualMedia`), Coil 3, downsampled local thumbnails |
| SDK Levels | `minSdk = 26`, `targetSdk = 36`, `compileSdk = 37.2` |

---

## Architecture Overview

```text
app/src/main/java/app/silo/notes/
├── core/           # Bidi text direction detector, locale-aware formatters, folder cycle validator
├── data/
│   ├── dao/        # Transactional Room + FTS4 queries
│   ├── database/   # SiloDatabase & explicit migration registry
│   ├── entities/   # Normalized Note, Folder, Tag, NoteTag, NoteBlock, ImageAttachment, Fts4 entities
│   ├── local/      # AttachmentStorageManager, SiloPreferencesRepository, SessionDraftStore, BackupAndExportManager
│   └── repositories/ # SiloNotesRepository (transactional graph persistence & FTS synchronization)
├── di/             # Hilt SingletonComponent bindings & providers
├── domain/
│   ├── model/      # Immutable domain models & InlineSpanOps range algebra
│   └── repository/ # Repository contracts
└── ui/
    ├── components/ # SiloLogoMark, SiloWordmark, SiloNoteCard, OrganizationDialogs, SiloIcons
    ├── editor/     # EditorStateReducer, EditorUndoHistory, BlockSpanVisualTransformation, NoteEditorScreen
    ├── navigation/ # Animated capsule bottom navigation & NavHost
    ├── screens/    # Home, Folders, Search, and Settings feature screens & ViewModels
    └── theme/      # Centralized SiloTokens & animated SiloTheme
```

---

## Build & Verification Instructions

Ensure **JDK 21** is active and `ANDROID_HOME` (or `local.properties` `sdk.dir`) points to your Android SDK installation.

```bash
# Assemble debug APK
./gradlew assembleDebug

# Run JVM unit & Robolectric Room/backup integration tests
./gradlew test

# Run Android Lint static analysis
./gradlew lint

# Run Compose instrumentation tests on a connected device or emulator
./gradlew connectedDebugAndroidTest
```
