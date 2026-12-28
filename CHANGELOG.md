# Changelog

All notable changes to **Silo** are documented in this file.

## [2.0.0] - 2026-12-28

### Visual Identity & Design System
- **New Brand Emblem & Adaptive Icons**: Replaced the v1 mark with the geometric **Monolith Chamber** S-vault emblem, custom launcher icon layers, and Android 13+ monochrome themed icon.
- **Expanded Theme Studio**: Added 3 new themes (**OLED Black**, **Nordic Mist**, **Sepia Paper**) alongside refined **Obsidian Ink**, **Warm Alabaster**, and **Midnight Indigo** (6 themes total).
- **Custom Accent Colors**: Added 8 harmonized accent presets (default **Terracotta Ember**) that dynamically adapt across all themes.
- **Typography & Layout Personalization**: Added 4 font pairings (**Editorial**, **Modern Sans**, **Classic Serif**, **Studio Mono**), font scale, line height, paragraph spacing, 3 card styles, 3 layout densities, 3 navigation bar styles, and an interactive Live Preview card in Settings.

### Editor & Arabic RTL
- **Fixed Arabic RTL Writing**: Resolved mid-line cursor/flow jumps by eliminating `IntrinsicSize.Min` on `BasicTextField` rows, adding revision-gated external state synchronization so active Arabic IME composition is never disrupted, and applying live UAX #9 per-paragraph `LocalLayoutDirection` and `TextDirection`.
- **Rich Block & Inline Formatting**: Added **Callout** and multiline **Code Block** (with one-tap copy), **Highlight** and **Link** inline styles, active pending typing styles (format without prior selection), paragraph alignment (`Start`/`Center`/`End`), and live Markdown prefix shortcuts (`# `, `- `, `[] `, `> `, ```` ``` ````, `---`).
- **Focus Mode, Reading Mode & Document Outline**: Added distraction-free Focus Mode, Read Mode toggle, estimated reading time, character count, and a clickable Heading Outline & Stats sheet.

### Word-Like Interactive Image Manipulation
- **Interactive Resizing**: Added selectable image frames with 4 corner drag handles, bottom resize handle, and live size/ratio HUD.
- **Image Controls & Persistence**: Added aspect-ratio lock/unlock, Left/Center/Right alignment, quick width presets (`40%`, `65%`, `85%`, `100%`), framing presets (`Original`, `16:9`, `4:3`, `1:1`), in-place image replacement, and full persistence across Room saves, session drafts, and `.zip` backups.

### Knowledge Features & Platform Integration
- **Rich Note Templates**: Added 6 bilingual templates (Blank, Meeting Notes, Daily Journal, Project Brief, Reading & Study, Checklist) plus default template selection.
- **Markdown Import & Note Duplication**: Import `.md`/`.txt` files directly into structured blocks and duplicate existing notes in one tap.
- **Private Locked Notes**: Added Room schema v2 (`MIGRATION_1_2`, non-destructive) with `is_locked` flag, masked card previews, and native Android `BiometricPrompt` / device-credential unlock.
- **Sorting, Shortcuts & Home Screen Widget**: Added note sorting options, Android Launcher App Shortcuts, and the offline **Silo Quick Capture** Home Screen Widget.

### Motion & Verification
- Added unified `SiloMotion` spring physics, press-scale micro-interactions, directional tab transitions, editor scale+slide transitions, animated save pulse dot, and reduced-motion accessibility compliance.
- Added comprehensive regression tests covering Arabic RTL/mixed direction, Word-like image resizing persistence, Room v1→v2 migration safety, DataStore customization persistence, and Compose UI instrumentation on Android 16.

## [1.0.0] - 2026-12-27

- Initial public release of Silo offline-first native Android notes app with block-based editor, nested folders, tags, Room FTS4 search, image attachments, Markdown/PlainText/ZIP export, SHA-256 local backup/restore, 3 themes, and English/Arabic localization.
