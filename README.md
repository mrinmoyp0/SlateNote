# SlateNote

An Android note-taking app for phones and tablets built around Android's Jetpack Ink (`androidx.ink`) API. Works with touch or any Android stylus.

## Features

- **Low-latency drawing (`androidx.ink` 1.0.0 + `input-motionprediction`)**:
  - Uses `InProgressStrokesView`, `MotionEventPredictor`, and unbuffered dispatch for responsive pen and finger ink rendering.
  - Includes a pressure-sensitive fountain pen, ballpoint pen, chisel highlighter, and dashed pen.
- **Stylus & touch gestures**:
  - **Stylus-only palm rejection** (enabled by default, toggleable to allow touch drawing): fingers pan and pinch-zoom (`0.2x`–`5.0x`) without leaving stray marks.
  - **Stylus side-button & eraser-end support**: maps `BUTTON_STYLUS_PRIMARY`/`SECONDARY` (single click, double click, or hold) and `TOOL_TYPE_ERASER` to actions like Eraser, Lasso, Undo, or switching tools.
  - **Draw & hold shape snapping**: pause briefly after drawing a line, circle/ellipse, rectangle, or triangle to snap it cleanly.
  - **Scribble to erase & circle to lasso**: scribble over strokes to erase, or draw a loop and hold to lasso-select.
  - **Multi-finger shortcuts & hover preview**: two-finger tap to undo, three-finger tap to redo, and an optional hover cursor ring.
  - **System handwriting input**: text fields, text boxes, and Text Document blocks support Android's native stylus handwriting input.
- **Documents & tools**:
  - **Three document modes**: paginated **Notebooks**, infinite **Whiteboards** (with a corner minimap), and block-based **Text Documents** (headings, checklists, callouts, code blocks, inline images, and Markdown/PDF export).
  - **Page layers**: add, rename, show/hide, lock, and delete layers per page.
  - **Study & layout tools**: interactive ruler with angle snapping, study tape (tap to hide/reveal), subject stickers and sticky notes, non-destructive image crop, object locking, alignment guides, laser pointer, and a customizable toolbar.
  - **Outlines, audio, links & inline math**: collapsible multi-level outlines, voice note recording (`MediaRecorder`), clickable URLs, and inline math evaluation (`24*18+sqrt(144)=`).
  - **Library organization**: nested folders with custom colors, batch selection, favorites, trash, full-text search, 8 paper templates, and 4 paper tones.
- **PDF & backups**:
  - Import PDFs for multi-page annotation via `PdfRenderer`, export documents to PDF or PNG, and back up or restore your library as a `.zip` archive.

## Tech Stack

- Kotlin `2.2.21`, Jetpack Compose (BOM `2026.06.00`), Material 3
- `androidx.ink` `1.0.0` (`ink-authoring`, `ink-brush`, `ink-geometry`, `ink-rendering`, `ink-storage`, `ink-strokes`)
- `androidx.input:input-motionprediction:1.0.1`
- `kotlinx-serialization-json:1.9.0`
- `compileSdk = 36` (`36.1`), `targetSdk = 36`, `minSdk = 26`

## Building & Testing

Set `JAVA_HOME` to JDK 17 or 21 and point `local.properties` (`sdk.dir=...`) to your Android SDK:

```bash
./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug assembleRelease lintDebug
```

Run instrumented Jetpack Ink JNI tests on a connected Android device or emulator:

```bash
./gradlew connectedDebugAndroidTest
```
