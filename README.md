# SlateNote

An Android tablet note-taking app tailored for the **Motorola Moto Pad 70 Pro** and **Moto Pen Pro**, built on Android's native low-latency **Jetpack Ink (`androidx.ink`)** engine.

## Highlights

- **Native Low-Latency Ink (`androidx.ink` 1.0.0 + `input-motionprediction` 1.0.1)**:
  - Uses `InProgressStrokesView` (front-buffered `CanvasInProgressStrokesRenderHelperV33` hardware pipeline on Android 13–16), `MotionEventPredictor`, and `View.requestUnbufferedDispatch()`.
  - Zero-flicker synchronous handoff to `ViewStrokeRenderer` / `CanvasStrokeRenderer`.
  - Stock brushes: **Fountain (Pressure Pen)** responding to 4,096 pressure levels and stroke dynamics, **Ballpoint (Marker)**, **Chisel Highlighter** (`SelfOverlap.DISCARD`), and **Dashed Pen**.
- **Moto Pen Pro Ergonomics**:
  - **Stylus-Only Palm Rejection** (enabled by default): fingers pan and two-finger pinch-zoom (`0.35x`–`5.0x`) without leaving stray marks.
  - **Moto Pen Side Button & Eraser End**: hold `BUTTON_STYLUS_PRIMARY`/`SECONDARY` to temporarily switch to **Eraser** or **Lasso**, and `TOOL_TYPE_ERASER` erases directly.
  - **Live Pen Hover Ring**: previews nib/eraser radius while hovering above the display.
  - **Native Android Stylus Handwriting**: text fields and on-page text boxes support Android's built-in handwriting input.
- **GoodNotes-Style Organization & Tools**:
  - Adaptive tablet sidebar: `All Documents`, `Favorites`, `Trash`, nested `Folders`, ZIP `Backup`/`Restore`, full-text search across notebook titles and text boxes, and Grid/List views.
  - 8 paper templates (`Blank`, `Wide Ruled`, `College Ruled`, `5mm Grid`, `Dotted Grid`, `Cornell Notes`, `Music Staff`, `Checklist`), 4 paper tones (`Crisp White`, `Warm Ivory`, `Legal Pad`, `Dark Slate`), and 4 page sizes including `16:10 Moto Pad`.
  - Mesh-accurate **Stroke Eraser** (with *Erase Highlighter Only* option), **Freeform Lasso** (move, resize, recolor, duplicate, delete), **Shapes** (`Line`, `Arrow`, `Rectangle`, `Circle`), **Text Boxes**, **Image Insertion**, **Page Thumbnails Grid** (reorder, duplicate, add, delete, bookmark), and per-page **Undo/Redo**.
- **PDF & Export Support**:
  - Import PDFs via Android `PdfRenderer` for multi-page ink annotation.
  - Export full notebooks to multi-page PDF (`PdfDocument`), export individual pages to PNG, and create/restore `.zip` backups.

## Tech Stack

- Kotlin `2.2.21`, Jetpack Compose (BOM `2026.06.00`), Material 3
- `androidx.ink` `1.0.0` (`ink-authoring`, `ink-brush`, `ink-geometry`, `ink-rendering`, `ink-storage`, `ink-strokes`)
- `androidx.input:input-motionprediction:1.0.1`
- `kotlinx-serialization-json:1.9.0`
- Targets `compileSdk = 36` (`36.1`), `targetSdk = 36`, `minSdk = 26`

## Building & Testing

Set `JAVA_HOME` to JDK 17 or 21 and point `local.properties` (`sdk.dir=...`) at your Android SDK:

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease lintDebug
```

Run instrumented Jetpack Ink JNI tests on a connected Android device/emulator:

```bash
./gradlew connectedDebugAndroidTest
```
