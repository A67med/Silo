# Silo

**SILO YOUR THOUGHTS, IN ONE PLACE.**

![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.5-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Release](https://img.shields.io/badge/Release-v2.0.0-D97757?style=flat-square)

Silo is a privacy-focused, offline-first native Android notes, writing, and personal knowledge application built with Kotlin and Jetpack Compose. Silo 2.0 introduces a reinvented editorial identity, rock-solid Arabic RTL & mixed-direction writing, Word-like interactive image resizing, deep visual customization, rich templates, private locked notes, and fluid physics-driven motion — with zero accounts, zero analytics, and zero internet permissions.

---

## Screenshots

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/silo-home.png" alt="Silo 2.0 Home Screen in Obsidian Ink" width="210" />
      <br />
      <sub><strong>Notes Overview</strong> — Masonry grid, Monolith Chamber brand mark, sorting, templates, and quick capture</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/silo-editor.png" alt="Silo 2.0 Rich Block Editor" width="210" />
      <br />
      <sub><strong>Rich Block Editor</strong> — Callouts, headings, code blocks, checklists, focus &amp; read modes, and live formatting</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/silo-folders.png" alt="Silo 2.0 Folders and Tags" width="210" />
      <br />
      <sub><strong>Folders &amp; Tags</strong> — Nested folder hierarchy with custom icons, accent colors, and tag counts</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/silo-settings-light.png" alt="Silo 2.0 Personalization Studio in Warm Alabaster" width="210" />
      <br />
      <sub><strong>Personalization Studio</strong> — Live preview, 6 themes (incl. OLED Black), 8 accents, and editorial typography</sub>
    </td>
  </tr>
</table>

---

## What's New in Silo 2.0

### Reinvented Visual Identity & Personalization Studio
- **New Monolith Chamber Emblem & Adaptive App Icon**: Custom sculptural geometric S-vault emblem with Terracotta Ember keystone nexus and Android 13+ monochrome themed icon support.
- **6 Curated Themes**: **Obsidian Ink**, **OLED Black** (`#000000`), **Warm Alabaster**, **Nordic Mist**, **Midnight Indigo**, and **Sepia Paper**.
- **8 Harmonized Accent Colors**: Terracotta Ember, Forest Sage, Cobalt Ink, Amber Gold, Amethyst Plum, Teal Mineral, Rose Clay, and Monochrome Ink — dynamically harmonized across every theme.
- **Typography & Layout Controls**: Choose from 4 font pairings (**Editorial**, **Modern Sans**, **Classic Serif**, **Studio Mono**), 4 font scales, 3 line heights, 3 paragraph spacings, 3 card styles (**Elevated**, **Outlined**, **Minimal**), 3 layout densities, and 3 navigation bar styles (**Floating Pill**, **Docked Bar**, **Compact Icons**) — all with an interactive **Live Preview** card.

### Upgraded Rich Block Editor & Bulletproof Arabic RTL
- **Fixed Arabic RTL & Mixed-Direction Editing**: Eliminated IME composition clobbering and `IntrinsicSize.Min` measurement glitches; implemented per-block UAX #9 bidirectional direction detection with synchronized per-paragraph `LocalLayoutDirection` and `TextDirection` so Arabic-only, English-only, and mixed Arabic/English paragraphs align, flow, and edit naturally without cursor jumps.
- **Rich Block Types**: Headings (H1–H3), Body, Caption, Checklists, Bullet & Numbered Lists, Quotes, **Callouts**, **Multiline Code Blocks** (with one-tap copy), Dividers, and Resizable Image blocks.
- **Rich Inline Formatting & Active Typing Styles**: Bold, Italic, Underline, Strikethrough, **Highlight**, Inline Code, and **Links** — works both on text selections and as live pending typing styles when the cursor is collapsed.
- **Paragraph Alignment, Focus Mode, Reading Mode & Outline**: Align paragraphs Start/Center/End, switch smoothly into distraction-free **Focus Mode** or **Reading Mode**, view **word count, character count, reading time**, and jump across headings via the **Document Outline**.
- **Smart Markdown Shortcuts**: Type `# `, `## `, `- `, `1. `, `[] `, `> `, `! `, ```` ``` ````, or `---` to transform blocks as you write.

### Word-Like Interactive Image Manipulation
- **Interactive Corner & Edge Drag Handles**: Tap any image to select it and drag corner or bottom handles to resize smoothly with a live dimension readout.
- **Aspect Ratio Lock & Framing Presets**: Preserves natural aspect ratio by default, with an optional unlock toggle for free resizing, quick width presets (`40%`, `65%`, `85%`, `100%`), framing presets (`Original`, `16:9`, `4:3`, `1:1`), **Left / Center / Right alignment**, in-place **Replace Image**, editable captions, and pinch-to-zoom fullscreen viewing.
- **Persistent & Memory-Efficient**: Dimensions, aspect overrides, crop presets, and alignment persist across Room saves, crash-recovery drafts, and `.zip` backups; Coil decodes images downsampled to rendered container bounds.

### Personal Knowledge & Productivity Expansion
- **6 Bilingual Note Templates**: Blank, Meeting Notes, Daily Journal, Project Brief, Reading & Study Notes, and Checklist — plus configurable default template.
- **Private Locked Notes**: Lock sensitive notes to hide card previews and require Android device biometric/PIN authentication (`BiometricPrompt`) to open.
- **Markdown Import & Export**: Import `.md` / `.txt` files directly into structured Silo blocks, or export to Markdown (`.md`), Plain Text (`.txt`), or ZIP bundles (`.zip`).
- **Sorting, Duplication, Launcher Shortcuts & Home Screen Widget**: Sort notes by edited date, created date, title, or word count; duplicate notes in one tap; launch quick capture from Android App Shortcuts or the **Silo Quick Capture** Home Screen Widget.
- **Fluid Motion System**: Consistent spring physics, directional screen transitions, tactile press-scale micro-interactions, animated save pulse indicator, and full support for Android's reduced-motion accessibility setting.

---

## Technical Overview

| Layer | Implementation |
| --- | --- |
| Language & UI | Kotlin 2.5, Jetpack Compose (BOM `2026.12.00`), Material 3 foundation + custom `SiloTheme` & `SiloMotion` |
| Architecture | Clean Architecture + MVVM with unidirectional `StateFlow` |
| Dependency Injection | Hilt + KSP |
| Persistence & Search | Room 2.8 (schema v2 with non-destructive `MIGRATION_1_2`, exported schemas, `@Fts4` full-text search) |
| Async & Preferences | Kotlin Coroutines & Flow, Jetpack DataStore (Preferences) |
| Serialization | Kotlinx Serialization (versioned `BlockPayload` v2 JSON & backup manifests) |
| Image Loading | Coil 3 (`coil-compose`) with size-bounded decoding |
| Android SDK | `minSdk = 26` (Android 8.0), `targetSdk = 36`, `compileSdk = 37.2` |

---

## Installation

### From GitHub Releases (Recommended)
1. Open the [Releases page](https://github.com/A67med/Silo/releases) and download the latest `Silo-v2.0.0-release.apk`.
2. Install the APK on any Android 8.0+ (API 26+) device.
3. Existing Silo `v1.0.0` users can install `v2.0.0` directly as an in-place upgrade — all existing notes, folders, tags, and images migrate non-destructively via `MIGRATION_1_2`.

### Building from Source

```bash
# 1. Clone the repository
git clone https://github.com/A67med/Silo.git
cd Silo

# 2. Configure local.properties with your Android SDK path:
#    sdk.dir=/path/to/Android/Sdk

# 3. Run unit, Arabic RTL, image persistence, and Room migration tests
./gradlew testDebugUnitTest

# 4. Run Android Lint static analysis
./gradlew lintDebug

# 5. Build the signed, minified release APK
./gradlew assembleRelease

# 6. Run Jetpack Compose UI & RTL tests on an Android device or emulator
./gradlew connectedDebugAndroidTest
```

On Windows PowerShell, use `.\gradlew.bat` in place of `./gradlew`.

---

## Privacy & Security

- **100% Offline-First**: Silo declares **zero** internet, network, analytics, or telemetry permissions in [AndroidManifest.xml](app/src/main/AndroidManifest.xml). The only declared permission is local-only `android.permission.USE_BIOMETRIC` for unlocking user-locked private notes.
- **Local Data Ownership**: Notes, metadata, thumbnails, and imported images reside exclusively inside app-private local storage (`silo_notes.db` and `filesDir/attachments/`).
- **Least-Privilege Media & Export**: Images use the Android Photo Picker (`PickVisualMedia`); exports, imports, and backups use the Storage Access Framework (SAF).

---

## Project Information

- **Application ID**: `app.silo.notes`
- **Version**: `2.0.0` (`versionCode = 2`)
- **Minimum SDK**: API 26 (Android 8.0)
- **Target SDK**: API 36
