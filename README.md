# SlateNote

An Android tablet note-taking app tailored for the **Motorola Moto Pad 70 Pro** and **Moto Pen Pro**, built on Android's native low-latency **Jetpack Ink (`androidx.ink`)** engine.

## Highlights

- **Native Low-Latency Ink (`androidx.ink` 1.0.0 + `input-motionprediction` 1.0.1)**:
  - Uses `InProgressStrokesView` (front-buffered `CanvasInProgressStrokesRenderHelperV33` hardware pipeline on Android 13–16), `MotionEventPredictor`, and `View.requestUnbufferedDispatch()`.
  - Zero-flicker synchronous handoff to `ViewStrokeRenderer` / `CanvasStrokeRenderer`.
  - Stock brushes: **Fountain (Pressure Pen)** responding to 4,096 pressure levels and stroke dynamics, **Ballpoint (Marker)**, **Chisel Highlighter** (`SelfOverlap.DISCARD`), and **Dashed Pen**.
- **Moto Pen Pro & Tablet Gestures**:
  - **Stylus-Only Palm Rejection** (enabled by default): fingers pan and two-finger pinch-zoom (`0.2x`–`5.0x`) without leaving stray marks.
  - **Moto Pen Side Button & Eraser End**: hold `BUTTON_STYLUS_PRIMARY`/`SECONDARY` to temporarily switch to **Eraser** or **Lasso**, and `TOOL_TYPE_ERASER` erases directly.
  - **Draw & Hold Shape Snapping**: pause briefly after drawing a line, circle/ellipse, rectangle, or triangle to snap cleanly.
  - **Scribble to Erase & Circle to Lasso**: scribble over ink to erase immediately, or circle existing notes and hold to lasso-select.
  - **2-Finger Tap Undo / 3-Finger Tap Redo** + **Live Pen Hover Ring**.
  - **Native Android Stylus Handwriting**: text fields, text boxes, and Text Document blocks accept system handwriting input.
- **Goodnotes-Parity Documents & Tools**:
  - **3 Document Modes**: **Notebooks** (paginated), **Infinite Whiteboards** (with corner minimap + Convert Page to Whiteboard), and **Text Documents** (block-based rich editor with H1–H3, checklists, callouts, code, inline images, and Markdown/PDF export).
  - **Page Layers**: add, rename, show/hide, lock, and delete layers per page.
  - **Interactive Ruler** (drag, rotate with angle snaps, edge-snapped straight lines), **Study Tape** (cover notes & tap to reveal/hide), **Stickers & Sticky Notes**, **Non-Destructive Image Crop**, **Object Lock**, **Alignment Snap Guides**, **Laser Pointer**, and **Customizable Toolbar**.
  - **Multi-Level Collapsible Outlines**, **Voice Notes Audio Recording** (`MediaRecorder`), **Clickable URLs**, and **On-Device Math Expression Evaluator** (`24*18+sqrt(144)=`).
  - **Library Organization**: nested **Folders** with custom colors, **Multi-Select** batch actions, `Favorites`, `Trash`, full-text search, 8 paper templates + 4 paper tones.
- **PDF & Backup Support**:
  - Import PDFs via Android `PdfRenderer` for multi-page annotation, export full notebooks/whiteboards/text docs to PDF (`PdfDocument`) or PNG, and export/restore `.zip` backups.

## Tech Stack

- Kotlin `2.2.21`, Jetpack Compose (BOM `2026.06.00`), Material 3
- `androidx.ink` `1.0.0` (`ink-authoring`, `ink-brush`, `ink-geometry`, `ink-rendering`, `ink-storage`, `ink-strokes`)
- `androidx.input:input-motionprediction:1.0.1`
- `kotlinx-serialization-json:1.9.0`
- Targets `compileSdk = 36` (`36.1`), `targetSdk = 36`, `minSdk = 26`

## Building & Testing

Set `JAVA_HOME` to JDK 17 or 21 and point `local.properties` (`sdk.dir=...`) at your Android SDK:

```bash
./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug assembleRelease lintDebug
```

Run instrumented Jetpack Ink JNI tests on a connected Android device/emulator:

```bash
./gradlew connectedDebugAndroidTest
```
