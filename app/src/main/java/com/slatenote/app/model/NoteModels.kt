package com.slatenote.app.model

import kotlinx.serialization.Serializable
import java.util.UUID

const val DEFAULT_LAYER_ID = "layer_default"
const val WHITEBOARD_CANVAS_SIZE = 12000f
const val CURRENT_CONFIG_SCHEMA_VERSION = 2

@Serializable
enum class DocumentKind(val label: String) {
    NOTEBOOK("Notebook"),
    WHITEBOARD("Whiteboard"),
    TEXT_DOCUMENT("Text Document")
}

@Serializable
enum class PageFlowMode(val label: String) {
    CONTINUOUS("Continuous"),
    BOOK("Book Style")
}

@Serializable
enum class PressureSensitivity(val label: String) {
    SOFT("Soft"),
    NATURAL("Natural"),
    FIRM("Dynamic")
}

@Serializable
enum class PenStyle(val label: String) {
    PRESSURE_PEN("Fountain"),
    BALLPOINT_PEN("Ballpoint"),
    HIGHLIGHTER("Highlighter"),
    DASHED_PEN("Dashed")
}

@Serializable
enum class EditorTool(val label: String) {
    PEN("Pen"),
    HIGHLIGHTER("Highlight"),
    ERASER("Eraser"),
    LASSO("Lasso"),
    SHAPE("Shapes"),
    TAPE("Tape"),
    TEXT("Text"),
    STICKER("Stickers"),
    IMAGE("Image"),
    LASER("Laser"),
    PAN("Pan")
}

@Serializable
enum class ShapeKind(val label: String) {
    LINE("Line"),
    ARROW("Arrow"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    TRIANGLE("Triangle")
}

@Serializable
enum class EraserMode(val label: String) {
    STROKE("Erase Whole Stroke"),
    HIGHLIGHTER_ONLY("Erase Highlighter Only")
}

@Serializable
enum class StylusButtonAction(val label: String) {
    ERASER("Hold to Erase"),
    LASSO("Hold for Lasso"),
    HOLD_PAN("Hold to Pan"),
    TOGGLE_ERASER("Toggle Eraser"),
    TOGGLE_HIGHLIGHTER("Toggle Highlighter"),
    TOGGLE_LASSO("Toggle Lasso"),
    CYCLE_PEN_STYLE("Cycle Pen Style"),
    CYCLE_COLOR("Next Ink Color"),
    CYCLE_THICKNESS("Next Thickness"),
    UNDO("Undo"),
    REDO("Redo"),
    QUICK_TOOL_MENU("Quick Tool Menu"),
    TOGGLE_ZOOM_LOCK("Toggle Zoom Lock"),
    TOGGLE_RULER("Toggle Ruler"),
    OPEN_STICKERS("Open Stickers"),
    ADD_PAGE("Add Page"),
    NONE("Disabled")
}

@Serializable
enum class PaperTemplate(val label: String) {
    BLANK("Blank"),
    RULED("Wide Ruled"),
    NARROW_RULED("College Ruled"),
    GRID("5mm Grid"),
    DOTTED("Dotted Grid"),
    CORNELL("Cornell Notes"),
    MUSIC_STAFF("Music Staff"),
    CHECKLIST("Checklist"),
    WHITEBOARD_DOTS("Whiteboard Dots")
}

@Serializable
enum class PaperColor(
    val argb: Long,
    val lineArgb: Long,
    val accentArgb: Long,
    val isDark: Boolean,
    val label: String
) {
    WHITE(
        argb = 0xFFFFFFFFL,
        lineArgb = 0xFFD9E2EC,
        accentArgb = 0xFFE57373,
        isDark = false,
        label = "Crisp White"
    ),
    IVORY(
        argb = 0xFFFCF8EC,
        lineArgb = 0xFFE6DCC4,
        accentArgb = 0xFFD97757,
        isDark = false,
        label = "Warm Ivory"
    ),
    YELLOW(
        argb = 0xFFFFF8D6,
        lineArgb = 0xFFE2D49B,
        accentArgb = 0xFFCC7A68,
        isDark = false,
        label = "Legal Pad"
    ),
    CHARCOAL(
        argb = 0xFF1B1F27,
        lineArgb = 0xFF2F3747,
        accentArgb = 0xFF5A6B89,
        isDark = true,
        label = "Dark Slate"
    )
}

@Serializable
enum class PageSizePreset(
    val width: Float,
    val height: Float,
    val label: String
) {
    A4_PORTRAIT(1240f, 1754f, "A4 Portrait"),
    A4_LANDSCAPE(1754f, 1240f, "A4 Landscape"),
    US_LETTER(1275f, 1650f, "US Letter"),
    TABLET_WIDE(1800f, 1125f, "16:10 Widescreen")
}

@Serializable
enum class CoverStyle(
    val primaryArgb: Long,
    val accentArgb: Long,
    val spineArgb: Long,
    val textArgb: Long,
    val label: String
) {
    MIDNIGHT_SLATE(0xFF1E293B, 0xFF38BDF8, 0xFF0F172A, 0xFFF8FAFC, "Midnight Slate"),
    CORAL_STUDIO(0xFFE15B64, 0xFFFFD166, 0xFFB83B45, 0xFFFFFFFF, "Coral Studio"),
    SAGE_BOTANICAL(0xFF2F6F5E, 0xFFA7D7C5, 0xFF1D4B3F, 0xFFF6FFF8, "Sage Botanical"),
    OCEAN_LINEN(0xFF1D4ED8, 0xFF93C5FD, 0xFF1E3A8A, 0xFFFFFFFF, "Ocean Linen"),
    AMBER_CRAFT(0xFFB45309, 0xFFFDE68A, 0xFF78350F, 0xFFFFFBEB, "Amber Craft"),
    PLUM_JOURNAL(0xFF6D28D9, 0xFFDDD6FE, 0xFF4C1D95, 0xFFFFFFFF, "Plum Journal"),
    GRAPHITE_PRO(0xFF27272A, 0xFFA1A1AA, 0xFF18181B, 0xFFFAFAFA, "Graphite Pro"),
    CREAM_CLASSIC(0xFFF1E9DA, 0xFFD97706, 0xFFD6C7AE, 0xFF1F2937, "Cream Classic")
}

@Serializable
enum class StickerCategory(val label: String) {
    STUDY("Study"),
    BIOLOGY("Biology"),
    COMPUTER_SCIENCE("Comp Sci"),
    PHYSICS("Physics"),
    MATHEMATICS("Maths"),
    CHEMISTRY("Chemistry")
}

@Serializable
enum class StickerKind(
    val category: StickerCategory,
    val label: String,
    val fillArgb: Long,
    val borderArgb: Long,
    val textArgb: Long
) {
    // Study & Notes
    STICKY_YELLOW(StickerCategory.STUDY, "Sticky Note", 0xFFFEF08AL, 0xFFEAB308L, 0xFF422006L),
    STICKY_PINK(StickerCategory.STUDY, "Rose Note", 0xFFFBCFE8L, 0xFFEC4899L, 0xFF500724L),
    STICKY_BLUE(StickerCategory.STUDY, "Sky Note", 0xFFBAE6FDL, 0xFF0284C7L, 0xFF082F49L),
    STICKY_GREEN(StickerCategory.STUDY, "Mint Note", 0xFFBBF7D0L, 0xFF16A34AL, 0xFF052E16L),
    BADGE_IMPORTANT(StickerCategory.STUDY, "IMPORTANT", 0xFFFEE2E2L, 0xFFDC2626L, 0xFF991B1BL),
    BADGE_DONE(StickerCategory.STUDY, "DONE ✓", 0xFFDCFCE7L, 0xFF16A34AL, 0xFF166534L),
    BADGE_REVIEW(StickerCategory.STUDY, "REVIEW ?", 0xFFFEF3C7L, 0xFFD97706L, 0xFF92400EL),
    FORMULA_BOX(StickerCategory.STUDY, "Formula", 0xFFE0E7FFL, 0xFF4F46E5L, 0xFF1E1B4BL),

    // Biology
    BIO_DNA(StickerCategory.BIOLOGY, "DNA Helix", 0xFFECFDF5L, 0xFF059669L, 0xFF064E3BL),
    BIO_CELL(StickerCategory.BIOLOGY, "Animal Cell", 0xFFFDF2F8L, 0xFFDB2777L, 0xFF831843L),
    BIO_MITOCHONDRIA(StickerCategory.BIOLOGY, "Mitochondria", 0xFFFFF7EDL, 0xFFEA580CL, 0xFF7C2D12L),
    BIO_NEURON(StickerCategory.BIOLOGY, "Neuron", 0xFFF5F3FFL, 0xFF7C3AEDL, 0xFF4C1D95L),
    BIO_MICROSCOPE(StickerCategory.BIOLOGY, "Microscope", 0xFFF0FDF4L, 0xFF16A34AL, 0xFF14532DL),
    BIO_LEAF(StickerCategory.BIOLOGY, "Chloroplast", 0xFFECFCCBL, 0xFF65A30DL, 0xFF365314L),

    // Computer Science
    CS_CPU(StickerCategory.COMPUTER_SCIENCE, "CPU Chip", 0xFFEFF6FFL, 0xFF2563EBL, 0xFF1E3A8AL),
    CS_BINARY_TREE(StickerCategory.COMPUTER_SCIENCE, "Binary Tree", 0xFFF0F9FFL, 0xFF0284C7L, 0xFF0C4A6EL),
    CS_LOGIC_GATE(StickerCategory.COMPUTER_SCIENCE, "Logic Gates", 0xFFFAF5FFL, 0xFF9333EAL, 0xFF581C87L),
    CS_FLOWCHART(StickerCategory.COMPUTER_SCIENCE, "Flowchart", 0xFFFEF9C3L, 0xFFCA8A04L, 0xFF713F12L),
    CS_TERMINAL(StickerCategory.COMPUTER_SCIENCE, "Code Block", 0xFF1E293BL, 0xFF38BDF8L, 0xFFF8FAFCL),
    CS_NETWORK(StickerCategory.COMPUTER_SCIENCE, "Graph / Net", 0xFFECFEFFL, 0xFF0891B2L, 0xFF164E63L),

    // Physics
    PHYS_ATOM(StickerCategory.PHYSICS, "Atom Model", 0xFFEFF6FFL, 0xFF1D4ED8L, 0xFF1E3A8AL),
    PHYS_WAVE(StickerCategory.PHYSICS, "Sine Wave", 0xFFF0FDFAL, 0xFF0D9488L, 0xFF134E4AL),
    PHYS_FORCES(StickerCategory.PHYSICS, "Force FBD", 0xFFFEF2F2L, 0xFFDC2626L, 0xFF7F1D1DL),
    PHYS_PENDULUM(StickerCategory.PHYSICS, "Pendulum", 0xFFFFFBEBL, 0xFFD97706L, 0xFF78350FL),
    PHYS_CIRCUIT(StickerCategory.PHYSICS, "Circuit V=IR", 0xFFFEFCE8L, 0xFFEAB308L, 0xFF713F12L),
    PHYS_PRISM(StickerCategory.PHYSICS, "Optics Prism", 0xFFF5F3FFL, 0xFF6366F1L, 0xFF312E81L),

    // Mathematics
    MATH_AXES(StickerCategory.MATHEMATICS, "XY Graph", 0xFFEEF2FFL, 0xFF4F46E5L, 0xFF312E81L),
    MATH_UNIT_CIRCLE(StickerCategory.MATHEMATICS, "Unit Circle", 0xFFECFEFFL, 0xFF0284C7L, 0xFF0C4A6EL),
    MATH_RIGHT_TRIANGLE(StickerCategory.MATHEMATICS, "Right Triangle", 0xFFFFF7EDL, 0xFFEA580CL, 0xFF7C2D12L),
    MATH_INTEGRAL(StickerCategory.MATHEMATICS, "Calculus ∫", 0xFFFDF4FFL, 0xFFC026D3L, 0xFF701A75L),
    MATH_VENN(StickerCategory.MATHEMATICS, "Venn Diagram", 0xFFF0FDF4L, 0xFF15803DL, 0xFF14532DL),
    MATH_CUBE(StickerCategory.MATHEMATICS, "3D Solid", 0xFFF1F5F9L, 0xFF475569L, 0xFF0F172AL),

    // Chemistry
    CHEM_BENZENE(StickerCategory.CHEMISTRY, "Benzene Ring", 0xFFFFF1F2L, 0xFFE11D48L, 0xFF881337L),
    CHEM_FLASK(StickerCategory.CHEMISTRY, "Lab Flask", 0xFFECFEFFL, 0xFF06B6D4L, 0xFF164E63L),
    CHEM_MOLECULE(StickerCategory.CHEMISTRY, "Molecule H₂O", 0xFFEFF6FFL, 0xFF2563EBL, 0xFF1E3A8AL),
    CHEM_PH_SCALE(StickerCategory.CHEMISTRY, "pH Scale", 0xFFF0FDF4L, 0xFF22C55EL, 0xFF14532DL),
    CHEM_ORBITAL(StickerCategory.CHEMISTRY, "p-Orbital", 0xFFFAF5FFL, 0xFFA855F7L, 0xFF581C87L)
}

@Serializable
enum class TextBlockType(val label: String) {
    H1("Heading 1"),
    H2("Heading 2"),
    H3("Heading 3"),
    BODY("Paragraph"),
    BULLET("Bullet List"),
    NUMBERED("Numbered"),
    CHECKLIST("Checklist"),
    CALLOUT("Callout"),
    CODE("Code")
}

@Serializable
data class NoteLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val visible: Boolean = true,
    val locked: Boolean = false
)

@Serializable
data class OutlineNode(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val pageId: String,
    val level: Int = 0,
    val collapsed: Boolean = false
)

@Serializable
data class AudioClipItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val title: String,
    val durationMs: Long = 0L,
    val pageId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class TextDocBlock(
    val id: String = UUID.randomUUID().toString(),
    val type: TextBlockType = TextBlockType.BODY,
    val text: String = "",
    val checked: Boolean = false,
    val imageFileName: String? = null
)

@Serializable
data class FolderItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val parentId: String? = null,
    val colorArgb: Long = 0xFF3B82F6,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class NotebookSummary(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val folderId: String? = null,
    val documentKind: DocumentKind = DocumentKind.NOTEBOOK,
    val pageFlowMode: PageFlowMode = PageFlowMode.CONTINUOUS,
    val coverStyle: CoverStyle = CoverStyle.MIDNIGHT_SLATE,
    val defaultTemplate: PaperTemplate = PaperTemplate.RULED,
    val defaultPaperColor: PaperColor = PaperColor.IVORY,
    val pageSize: PageSizePreset = PageSizePreset.A4_PORTRAIT,
    val pageIds: List<String> = emptyList(),
    val outlines: List<OutlineNode> = emptyList(),
    val audioClips: List<AudioClipItem> = emptyList(),
    val starred: Boolean = false,
    val trashed: Boolean = false,
    val isPdfBacked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
data class LibrarySnapshot(
    val folders: List<FolderItem> = emptyList(),
    val notebooks: List<NotebookSummary> = emptyList()
)

@Serializable
data class SerializedStroke(
    val id: String = UUID.randomUUID().toString(),
    val penStyle: PenStyle,
    val colorArgb: Long,
    val size: Float,
    val epsilon: Float,
    val encodedInputBatchBase64: String,
    val layerId: String = DEFAULT_LAYER_ID
)

@Serializable
data class NoteTextBox(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val width: Float = 420f,
    val text: String = "",
    val colorArgb: Long = 0xFF111827,
    val fontSizeSp: Float = 18f,
    val isBold: Boolean = false,
    val layerId: String = DEFAULT_LAYER_ID,
    val locked: Boolean = false
)

@Serializable
data class NoteImageItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val layerId: String = DEFAULT_LAYER_ID,
    val locked: Boolean = false
)

@Serializable
data class NoteTapeItem(
    val id: String = UUID.randomUUID().toString(),
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float = 36f,
    val colorArgb: Long = 0xFFFDE68AL,
    val revealed: Boolean = false,
    val layerId: String = DEFAULT_LAYER_ID,
    val locked: Boolean = false
)

@Serializable
data class NoteStickerItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: StickerKind,
    val x: Float,
    val y: Float,
    val width: Float = 240f,
    val height: Float = 170f,
    val label: String = "",
    val layerId: String = DEFAULT_LAYER_ID,
    val locked: Boolean = false
)

@Serializable
data class NotePageData(
    val id: String = UUID.randomUUID().toString(),
    val pageNumber: Int = 1,
    val width: Float = PageSizePreset.A4_PORTRAIT.width,
    val height: Float = PageSizePreset.A4_PORTRAIT.height,
    val template: PaperTemplate = PaperTemplate.RULED,
    val paperColor: PaperColor = PaperColor.IVORY,
    val bookmarked: Boolean = false,
    val pdfFileName: String? = null,
    val pdfPageIndex: Int? = null,
    val layers: List<NoteLayer> = listOf(NoteLayer(id = DEFAULT_LAYER_ID, name = "Layer 1")),
    val strokes: List<SerializedStroke> = emptyList(),
    val textBoxes: List<NoteTextBox> = emptyList(),
    val images: List<NoteImageItem> = emptyList(),
    val tapes: List<NoteTapeItem> = emptyList(),
    val stickers: List<NoteStickerItem> = emptyList(),
    val textBlocks: List<TextDocBlock> = emptyList()
)

@Serializable
data class PenWorkspaceConfig(
    val activePenStyle: PenStyle = PenStyle.PRESSURE_PEN,
    val activeColorArgb: Long = 0xFF0F172A,
    val activeThicknessIndex: Int = 1,
    val thicknessPresets: List<Float> = listOf(1.8f, 3.4f, 5.6f, 9.2f, 14.5f),
    val highlighterThicknessPresets: List<Float> = listOf(16f, 24f, 34f, 46f, 60f),
    val penColorSwatches: List<Long> = listOf(
        0xFF0F172A,
        0xFF1D4ED8,
        0xFFDC2626,
        0xFF059669,
        0xFF7C3AED,
        0xFFF8FAFC
    ),
    val highlighterColorArgb: Long = 0xFFFACC15,
    val highlighterSwatches: List<Long> = listOf(
        0xFFFACC15,
        0xFF4ADE80,
        0xFF38BDF8,
        0xFFFB7185,
        0xFFC084FC
    ),
    val highlighterSize: Float = 34f,
    val eraserMode: EraserMode = EraserMode.STROKE,
    val eraserRadius: Float = 26f,
    val stylusOnlyMode: Boolean = true,
    val pressureSensitivity: PressureSensitivity = PressureSensitivity.NATURAL,
    val zoomLocked: Boolean = false,
    val stylusButtonAction: StylusButtonAction = StylusButtonAction.ERASER,
    val stylusButtonClickAction: StylusButtonAction = StylusButtonAction.TOGGLE_ERASER,
    val stylusButtonDoubleClickAction: StylusButtonAction = StylusButtonAction.UNDO,
    val shapeKind: ShapeKind = ShapeKind.LINE,
    val showHoverCursor: Boolean = true,
    val drawAndHoldShapes: Boolean = true,
    val scribbleToErase: Boolean = false,
    val circleToLasso: Boolean = true,
    val twoFingerTapUndo: Boolean = true,
    val snapAlignmentGuides: Boolean = true,
    val showRuler: Boolean = false,
    val rulerCenterX: Float = 620f,
    val rulerCenterY: Float = 680f,
    val rulerAngleDegrees: Float = 0f,
    val tapeColorArgb: Long = 0xFFFDE68AL,
    val studioThemeId: String = "studio-bone",
    val autoCheckUpdates: Boolean = true,
    val lastUpdateCheckDate: String? = null,
    val lastUpdatePromptDate: String? = null,
    val skippedUpdateVersion: String? = null,
    val configSchemaVersion: Int = 0,
    val visibleToolbarTools: List<EditorTool> = listOf(
        EditorTool.PEN,
        EditorTool.HIGHLIGHTER,
        EditorTool.ERASER,
        EditorTool.LASSO,
        EditorTool.SHAPE,
        EditorTool.TAPE,
        EditorTool.STICKER,
        EditorTool.TEXT,
        EditorTool.IMAGE,
        EditorTool.LASER,
        EditorTool.PAN
    )
)

enum class LibraryDestination {
    ALL_DOCUMENTS,
    FAVORITES,
    TRASH
}

enum class LibraryFilterTab(val label: String) {
    ALL("All"),
    RECENT("Recent"),
    FAVORITES("Favorites"),
    BOARDS("Boards"),
    DOCS("Docs")
}

data class RecentNotePreview(
    val notebookId: String,
    val snippetLines: List<String> = emptyList(),
    val strokeCount: Int = 0,
    val textBoxCount: Int = 0,
    val stickerCount: Int = 0,
    val imageCount: Int = 0,
    val template: PaperTemplate = PaperTemplate.RULED,
    val isDarkPaper: Boolean = false
)

enum class LibrarySortOrder(val label: String) {
    RECENT("Last Modified"),
    TITLE("Name A–Z"),
    CREATED("Date Created")
}
