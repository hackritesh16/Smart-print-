package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.export.ExportFormat
import com.example.core.export.ExportOutcome
import com.example.core.imaging.ImageImportManager
import com.example.core.model.PageMargins
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.print.PrintSettings
import com.example.core.scanner.DocQuad
import com.example.core.scanner.DocumentCombineLayoutMode
import com.example.core.scanner.DocumentCombineResult
import com.example.core.scanner.DocumentCombinerEngine
import com.example.core.scanner.DocumentEnhanceParams
import com.example.core.scanner.DocumentExportAndPrintManager
import com.example.core.scanner.DocumentFilterMode
import com.example.core.scanner.DocumentImageProcessor
import com.example.core.scanner.DocumentPlacement
import com.example.core.scanner.DocumentPresetData
import com.example.core.scanner.DocumentProjectData
import com.example.core.scanner.DocumentSheetConfig
import com.example.core.scanner.PlacementCorner
import com.example.core.scanner.ScannedDocumentPage
import com.example.core.units.PhysicalUnit
import com.example.data.local.SmartIdDatabase
import com.example.data.local.SmartIdRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class DocumentScannerUiState(
    val documents: List<ScannedDocumentPage> = emptyList(),
    val activeDocumentId: String? = null,
    val config: DocumentSheetConfig = DocumentSheetConfig(),
    val combineResult: DocumentCombineResult = DocumentCombinerEngine.arrangeDocuments(
        DocumentSheetConfig(),
        emptyList()
    ),
    val selectedPlacementId: String? = null,
    val currentProjectId: Long = 0L,
    val currentProjectName: String = "",
    val savedProjects: List<DocumentProjectData> = emptyList(),
    val presets: List<DocumentPresetData> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isBusy: Boolean = false,
    val busyMessage: String? = null,
    val snackbarMessage: String? = null,
    val lastExportOutcome: ExportOutcome? = null
) {
    val activeDocument: ScannedDocumentPage?
        get() = documents.firstOrNull { it.id == activeDocumentId } ?: documents.firstOrNull()

    val selectedPlacement: DocumentPlacement?
        get() = combineResult.placements.firstOrNull { it.placementId == selectedPlacementId }

    val nonRecentProjects: List<DocumentProjectData>
        get() = savedProjects.filter { !it.isRecentPrint }

    val recentDocumentPrints: List<DocumentProjectData>
        get() = savedProjects.filter { it.isRecentPrint }
}

class DocumentScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SmartIdDatabase.getInstance(application)
    private val repository = SmartIdRepository(
        presetDao = db.presetDao(),
        projectDao = db.projectDao(),
        calibrationDao = db.calibrationDao(),
        documentProjectDao = db.documentProjectDao(),
        documentPresetDao = db.documentPresetDao()
    )
    private val imageImportManager = ImageImportManager(application)
    val exportAndPrintManager = DocumentExportAndPrintManager(application)

    private val _uiState = MutableStateFlow(DocumentScannerUiState())
    val uiState: StateFlow<DocumentScannerUiState> = _uiState.asStateFlow()

    private var pendingCameraFile: File? = null
    private val undoStack = ArrayDeque<List<DocumentPlacement>>()
    private val redoStack = ArrayDeque<List<DocumentPlacement>>()

    init {
        viewModelScope.launch { repository.ensureDefaultsSeeded() }
        viewModelScope.launch {
            repository.documentProjects?.collect { list ->
                _uiState.update { it.copy(savedProjects = list) }
            }
        }
        viewModelScope.launch {
            repository.documentPresets?.collect { list ->
                _uiState.update { it.copy(presets = list) }
            }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun postMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun createCameraUri(): Uri {
        val (uri, file) = imageImportManager.createCameraCaptureUri()
        pendingCameraFile = file
        return uri
    }

    fun onCameraCaptured(success: Boolean, replaceDocumentId: String? = null) {
        val file = pendingCameraFile
        pendingCameraFile = null
        if (!success || file == null || !file.exists()) return
        importDocumentUris(listOf(Uri.fromFile(file)), replaceDocumentId)
    }

    fun importDocumentUris(uris: List<Uri>, replaceDocumentId: String? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isBusy = true, busyMessage = "Detecting document edges & corners offline...")
            }
            val imported = mutableListOf<ScannedDocumentPage>()
            var failCount = 0
            var pageNum = _uiState.value.documents.size + 1

            for (uri in uris) {
                val res = imageImportManager.importFromUri(uri)
                if (res.isSuccess) {
                    val data = res.getOrThrow()
                    val detection = DocumentImageProcessor.detectDocument(
                        filePath = data.localFilePath,
                        sourceWidthPx = data.widthPx,
                        sourceHeightPx = data.heightPx
                    )
                    imported.add(
                        ScannedDocumentPage(
                            label = "Page ${pageNum++}",
                            sourceImagePath = data.localFilePath,
                            sourceWidthPx = data.widthPx,
                            sourceHeightPx = data.heightPx,
                            quad = detection.quad,
                            detectionSucceeded = detection.succeeded,
                            detectionMessage = detection.message,
                            rotationQuarterTurns = 0,
                            straightenDegrees = 0f,
                            orientationSuggestion = detection.orientationSuggestion,
                            enhanceParams = DocumentEnhanceParams.DEFAULT,
                            rectifiedAspectRatio = detection.rectifiedAspectRatio
                        )
                    )
                } else {
                    failCount++
                }
            }

            if (imported.isNotEmpty()) {
                _uiState.update { state ->
                    val nextDocs = if (replaceDocumentId != null) {
                        val rep = imported.first()
                        state.documents.map { existing ->
                            if (existing.id == replaceDocumentId) {
                                rep.copy(id = existing.id, label = existing.label)
                            } else existing
                        }
                    } else {
                        state.documents + imported
                    }
                    val detectedCount = imported.count { it.detectionSucceeded }
                    val msg = when {
                        failCount > 0 -> "Imported ${imported.size} page(s); $failCount could not be read."
                        detectedCount == imported.size -> "Imported ${imported.size} page(s) — edges detected automatically."
                        else -> "Imported ${imported.size} page(s) — refine corners manually where needed."
                    }
                    recomputeLayout(
                        state.copy(
                            documents = nextDocs,
                            activeDocumentId = replaceDocumentId ?: imported.first().id,
                            isBusy = false,
                            busyMessage = null,
                            snackbarMessage = msg
                        ),
                        keepManual = state.config.layoutMode == DocumentCombineLayoutMode.MANUAL
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        snackbarMessage = "Unsupported image file. Please select JPG, PNG, or WebP photos."
                    )
                }
            }
        }
    }

    fun selectDocument(documentId: String) {
        _uiState.update { it.copy(activeDocumentId = documentId) }
    }

    fun moveDocumentOrder(index: Int, delta: Int) {
        _uiState.update { state ->
            val target = index + delta
            if (index !in state.documents.indices || target !in state.documents.indices) return@update state
            val mutable = state.documents.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            recomputeLayout(state.copy(documents = mutable), keepManual = false)
        }
    }

    fun removeDocument(documentId: String) {
        _uiState.update { state ->
            val next = state.documents.filterNot { it.id == documentId }
            val nextActive = if (state.activeDocumentId == documentId) next.firstOrNull()?.id else state.activeDocumentId
            val nextPlacements = state.combineResult.placements.filterNot { it.documentId == documentId }
            recomputeLayout(
                state.copy(
                    documents = next,
                    activeDocumentId = nextActive,
                    combineResult = state.combineResult.copy(placements = nextPlacements)
                ),
                keepManual = state.config.layoutMode == DocumentCombineLayoutMode.MANUAL
            )
        }
    }

    fun updateDocumentQuad(documentId: String, quad: DocQuad) {
        updateDocument(documentId) { doc ->
            val aspect = DocumentImageProcessor.computeRectifiedAspectRatio(
                quad = quad,
                sourceWidthPx = doc.sourceWidthPx,
                sourceHeightPx = doc.sourceHeightPx,
                rotationQuarterTurns = doc.rotationQuarterTurns
            )
            doc.copy(quad = quad, rectifiedAspectRatio = aspect)
        }
    }

    fun redetectDocumentEdges(documentId: String) {
        val doc = _uiState.value.documents.firstOrNull { it.id == documentId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Detecting document boundaries...") }
            val detection = DocumentImageProcessor.detectDocument(
                filePath = doc.sourceImagePath,
                sourceWidthPx = doc.sourceWidthPx,
                sourceHeightPx = doc.sourceHeightPx
            )
            _uiState.update { state ->
                val updated = state.documents.map { item ->
                    if (item.id == documentId) {
                        val aspect = DocumentImageProcessor.computeRectifiedAspectRatio(
                            quad = detection.quad,
                            sourceWidthPx = item.sourceWidthPx,
                            sourceHeightPx = item.sourceHeightPx,
                            rotationQuarterTurns = item.rotationQuarterTurns
                        )
                        item.copy(
                            quad = detection.quad,
                            detectionSucceeded = detection.succeeded,
                            detectionMessage = detection.message,
                            orientationSuggestion = detection.orientationSuggestion,
                            rectifiedAspectRatio = aspect
                        )
                    } else item
                }
                recomputeLayout(
                    state.copy(
                        documents = updated,
                        isBusy = false,
                        busyMessage = null,
                        snackbarMessage = detection.message
                    ),
                    keepManual = state.config.layoutMode == DocumentCombineLayoutMode.MANUAL
                )
            }
        }
    }

    fun rotateDocument(documentId: String, deltaQuarterTurns: Int) {
        updateDocument(documentId) { doc ->
            val nextTurns = ((doc.rotationQuarterTurns + deltaQuarterTurns) % 4 + 4) % 4
            val aspect = DocumentImageProcessor.computeRectifiedAspectRatio(
                quad = doc.quad,
                sourceWidthPx = doc.sourceWidthPx,
                sourceHeightPx = doc.sourceHeightPx,
                rotationQuarterTurns = nextTurns
            )
            doc.copy(
                rotationQuarterTurns = nextTurns,
                rectifiedAspectRatio = aspect,
                orientationSuggestion = doc.orientationSuggestion?.copy(dismissed = true)
            )
        }
    }

    fun applyOrientationSuggestion(documentId: String) {
        val doc = _uiState.value.documents.firstOrNull { it.id == documentId } ?: return
        val sug = doc.orientationSuggestion ?: return
        rotateDocument(documentId, sug.suggestedQuarterTurns)
        postMessage("Rotated ${doc.label} by ${sug.suggestedDegrees}°.")
    }

    fun dismissOrientationSuggestion(documentId: String) {
        updateDocument(documentId) { doc ->
            doc.copy(orientationSuggestion = doc.orientationSuggestion?.copy(dismissed = true))
        }
    }

    fun updateStraighten(documentId: String, degrees: Float) {
        updateDocument(documentId) { it.copy(straightenDegrees = degrees.coerceIn(-15f, 15f)) }
    }

    fun updateFilterMode(documentId: String, mode: DocumentFilterMode) {
        updateDocument(documentId) { doc ->
            doc.copy(enhanceParams = doc.enhanceParams.copy(filterMode = mode))
        }
    }

    fun applyFilterToAllDocuments(mode: DocumentFilterMode) {
        _uiState.update { state ->
            if (state.documents.isEmpty()) return@update state
            val updated = state.documents.map { doc ->
                doc.copy(enhanceParams = doc.enhanceParams.copy(filterMode = mode))
            }
            state.copy(
                documents = updated,
                snackbarMessage = "Applied ${mode.label} to all ${updated.size} page(s)."
            )
        }
    }

    fun updateEnhanceParams(documentId: String, transform: (DocumentEnhanceParams) -> DocumentEnhanceParams) {
        updateDocument(documentId) { doc ->
            doc.copy(enhanceParams = transform(doc.enhanceParams))
        }
    }

    fun resetDocumentEdits(documentId: String) {
        updateDocument(documentId) { doc ->
            val aspect = DocumentImageProcessor.computeRectifiedAspectRatio(
                quad = DocQuad.DEFAULT_INSET,
                sourceWidthPx = doc.sourceWidthPx,
                sourceHeightPx = doc.sourceHeightPx,
                rotationQuarterTurns = 0
            )
            doc.copy(
                quad = DocQuad.DEFAULT_INSET,
                rotationQuarterTurns = 0,
                straightenDegrees = 0f,
                enhanceParams = DocumentEnhanceParams.ORIGINAL_CLEAN,
                rectifiedAspectRatio = aspect
            )
        }
        postMessage("Document scan edits reset.")
    }

    // A4 Combine Layout & Page Settings
    fun setLayoutMode(mode: DocumentCombineLayoutMode) {
        _uiState.update { state ->
            val nextCfg = state.config.copy(layoutMode = mode)
            recomputeLayout(
                state.copy(config = nextCfg),
                keepManual = (mode == DocumentCombineLayoutMode.MANUAL)
            )
        }
    }

    fun updatePaperPreset(preset: PaperSizePreset) {
        updateSheetConfig { cfg ->
            if (preset == PaperSizePreset.CUSTOM) cfg.copy(paperPresetId = preset.id)
            else cfg.copy(paperPresetId = preset.id, paperWidthMm = preset.widthMm, paperHeightMm = preset.heightMm)
        }
    }

    fun updateCustomPaper(widthMm: Double, heightMm: Double) {
        updateSheetConfig { cfg ->
            cfg.copy(paperPresetId = PaperSizePreset.CUSTOM.id, paperWidthMm = widthMm, paperHeightMm = heightMm)
        }
    }

    fun updateOrientation(orientation: PageOrientation) {
        updateSheetConfig { it.copy(orientation = orientation) }
    }

    fun updateMargins(transform: (PageMargins) -> PageMargins) {
        updateSheetConfig { it.copy(margins = transform(it.margins)) }
    }

    fun updateGapMm(gapMm: Double) {
        updateSheetConfig { it.copy(gapMm = gapMm.coerceIn(0.0, 30.0)) }
    }

    fun setSnapToGuides(enabled: Boolean) {
        _uiState.update { it.copy(config = it.config.copy(snapToGuides = enabled)) }
    }

    fun updateDisplayUnit(unit: PhysicalUnit) {
        _uiState.update { it.copy(config = it.config.copy(displayUnit = unit)) }
    }

    // Interactive Manual Layout Actions + Undo/Redo
    fun selectPlacement(placementId: String?) {
        _uiState.update { it.copy(selectedPlacementId = placementId) }
    }

    private fun pushUndoSnapshot(current: List<DocumentPlacement>) {
        if (undoStack.size >= 25) undoStack.removeFirst()
        undoStack.addLast(current)
        redoStack.clear()
    }

    fun recordUndoCheckpoint() {
        pushUndoSnapshot(_uiState.value.combineResult.placements)
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty()) }
    }

    fun undoLayout() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        redoStack.addLast(_uiState.value.combineResult.placements)
        applyManualPlacements(prev)
    }

    fun redoLayout() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(_uiState.value.combineResult.placements)
        applyManualPlacements(next)
    }

    fun movePlacement(placementId: String, dxMm: Double, dyMm: Double) {
        val state = _uiState.value
        val curList = state.combineResult.placements
        val target = curList.firstOrNull { it.placementId == placementId } ?: return
        val siblings = curList.filter { it.pageIndex == target.pageIndex }
        val moved = DocumentCombinerEngine.moveWithSnap(target, dxMm, dyMm, state.config, siblings)
        val updated = curList.map { if (it.placementId == placementId) moved else it }
        applyManualPlacements(updated)
    }

    fun resizePlacement(placementId: String, scaleFactor: Double, recordUndo: Boolean = false) {
        val state = _uiState.value
        val curList = state.combineResult.placements
        val target = curList.firstOrNull { it.placementId == placementId } ?: return
        val doc = state.documents.firstOrNull { it.id == target.documentId } ?: return
        if (recordUndo) pushUndoSnapshot(curList)
        val resized = DocumentCombinerEngine.resizePlacement(target, scaleFactor, state.config, doc.rectifiedAspectRatio)
        val updated = curList.map { if (it.placementId == placementId) resized else it }
        applyManualPlacements(updated)
    }

    fun resizePlacementFromCorner(
        placementId: String,
        corner: PlacementCorner,
        pointerXMm: Double,
        pointerYMm: Double
    ) {
        val state = _uiState.value
        val curList = state.combineResult.placements
        val target = curList.firstOrNull { it.placementId == placementId } ?: return
        val doc = state.documents.firstOrNull { it.id == target.documentId } ?: return
        val resized = DocumentCombinerEngine.resizePlacementFromCorner(
            target = target,
            corner = corner,
            pointerXMm = pointerXMm,
            pointerYMm = pointerYMm,
            config = state.config,
            aspectRatio = doc.rectifiedAspectRatio
        )
        val updated = curList.map { if (it.placementId == placementId) resized else it }
        applyManualPlacements(updated)
    }

    fun rotatePlacement(placementId: String, deltaDeg: Float) {
        val state = _uiState.value
        val curList = state.combineResult.placements
        pushUndoSnapshot(curList)
        val updated = curList.map { p ->
            if (p.placementId == placementId) {
                p.copy(rotationDegrees = (p.rotationDegrees + deltaDeg) % 360f)
            } else p
        }
        applyManualPlacements(updated)
    }

    fun togglePlacementAspectLock(placementId: String) {
        val curList = _uiState.value.combineResult.placements
        val updated = curList.map { p ->
            if (p.placementId == placementId) p.copy(lockAspectRatio = !p.lockAspectRatio) else p
        }
        applyManualPlacements(updated)
    }

    fun centerPlacement(placementId: String, horizontal: Boolean, vertical: Boolean) {
        val state = _uiState.value
        val curList = state.combineResult.placements
        pushUndoSnapshot(curList)
        val pageW = state.config.effectivePaperWidthMm
        val pageH = state.config.effectivePaperHeightMm
        val updated = curList.map { p ->
            if (p.placementId == placementId) {
                p.copy(
                    xMm = if (horizontal) (pageW - p.widthMm) / 2.0 else p.xMm,
                    yMm = if (vertical) (pageH - p.heightMm) / 2.0 else p.yMm
                )
            } else p
        }
        applyManualPlacements(updated)
    }

    fun changePlacementZOrder(placementId: String, bringForward: Boolean) {
        val curList = _uiState.value.combineResult.placements
        pushUndoSnapshot(curList)
        val maxZ = curList.maxOfOrNull { it.zIndex } ?: 0
        val minZ = curList.minOfOrNull { it.zIndex } ?: 0
        val updated = curList.map { p ->
            if (p.placementId == placementId) {
                p.copy(zIndex = if (bringForward) maxZ + 1 else minZ - 1)
            } else p
        }
        applyManualPlacements(updated)
    }

    fun duplicatePlacement(placementId: String) {
        val state = _uiState.value
        val curList = state.combineResult.placements
        val orig = curList.firstOrNull { it.placementId == placementId } ?: return
        pushUndoSnapshot(curList)
        val copy = orig.copy(
            placementId = UUID.randomUUID().toString(),
            xMm = (orig.xMm + 8.0).coerceAtMost(state.config.effectivePaperWidthMm - orig.widthMm),
            yMm = (orig.yMm + 8.0).coerceAtMost(state.config.effectivePaperHeightMm - orig.heightMm),
            zIndex = (curList.maxOfOrNull { it.zIndex } ?: 0) + 1
        )
        applyManualPlacements(curList + copy, selectId = copy.placementId)
    }

    fun deletePlacement(placementId: String) {
        val curList = _uiState.value.combineResult.placements
        pushUndoSnapshot(curList)
        val updated = curList.filterNot { it.placementId == placementId }
        applyManualPlacements(updated, selectId = null)
    }

    fun resetPositionsToAuto() {
        val state = _uiState.value
        pushUndoSnapshot(state.combineResult.placements)
        val autoCfg = state.config.copy(layoutMode = DocumentCombineLayoutMode.AUTO_FIT)
        _uiState.update { cur ->
            recomputeLayout(cur.copy(config = autoCfg), keepManual = false)
        }
        postMessage("Reset placements to Auto Fit.")
    }

    // Document Presets & Projects
    fun applyDocumentPreset(preset: DocumentPresetData) {
        _uiState.update { state ->
            recomputeLayout(
                state.copy(
                    config = preset.config,
                    snackbarMessage = "Loaded document preset: ${preset.name}"
                ),
                keepManual = false
            )
        }
    }

    fun saveCurrentDocumentPreset(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveDocumentPreset(DocumentPresetData(name = name.trim(), config = _uiState.value.config))
            postMessage("Saved layout preset \"$name\".")
        }
    }

    fun deleteDocumentPreset(id: Long) {
        viewModelScope.launch { repository.deleteDocumentPreset(id) }
    }

    fun saveDocumentProject(name: String, asRecentPrint: Boolean = false) {
        val state = _uiState.value
        if (state.documents.isEmpty()) {
            postMessage("Import at least one document first.")
            return
        }
        val title = name.ifBlank {
            val ts = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date())
            "A4 Document Sheet — $ts"
        }
        viewModelScope.launch {
            val savedId = repository.saveDocumentProject(
                DocumentProjectData(
                    id = if (asRecentPrint) 0L else state.currentProjectId,
                    name = title,
                    config = state.config,
                    documents = state.documents,
                    placements = state.combineResult.placements,
                    totalPages = state.combineResult.totalPages,
                    isRecentPrint = asRecentPrint
                )
            )
            if (!asRecentPrint) {
                _uiState.update {
                    it.copy(
                        currentProjectId = savedId,
                        currentProjectName = title,
                        snackbarMessage = "Saved project \"$title\" offline."
                    )
                }
            }
        }
    }

    fun openDocumentProject(project: DocumentProjectData) {
        val validDocs = project.documents.filter { File(it.sourceImagePath).exists() }
        val validIds = validDocs.map { it.id }.toSet()
        val validPlacements = project.placements.filter { it.documentId in validIds }
        undoStack.clear()
        redoStack.clear()
        _uiState.update { state ->
            recomputeLayout(
                state.copy(
                    config = project.config,
                    documents = validDocs,
                    activeDocumentId = validDocs.firstOrNull()?.id,
                    currentProjectId = if (project.isRecentPrint) 0L else project.id,
                    currentProjectName = project.name,
                    combineResult = state.combineResult.copy(placements = validPlacements),
                    snackbarMessage = "Opened \"${project.name}\"."
                ),
                keepManual = project.config.layoutMode == DocumentCombineLayoutMode.MANUAL && validPlacements.isNotEmpty()
            )
        }
    }

    fun renameDocumentProject(id: Long, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.renameDocumentProject(id, newName)
            postMessage("Renamed project to \"$newName\".")
        }
    }

    fun duplicateDocumentProject(project: DocumentProjectData) {
        viewModelScope.launch {
            repository.saveDocumentProject(
                project.copy(
                    id = 0L,
                    name = "${project.name} (Copy)",
                    isRecentPrint = false,
                    updatedAt = System.currentTimeMillis()
                )
            )
            postMessage("Duplicated \"${project.name}\".")
        }
    }

    fun deleteDocumentProject(id: Long) {
        viewModelScope.launch {
            repository.deleteDocumentProject(id)
            postMessage("Document project deleted.")
        }
    }

    // Export & Print
    fun exportDocuments(format: ExportFormat, onShareReady: ((Intent) -> Unit)? = null) {
        val state = _uiState.value
        if (!state.combineResult.isValid || state.combineResult.totalPages <= 0) {
            postMessage(state.combineResult.errorMessage ?: "Add documents before exporting.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Rendering ${format.label} @ ${state.config.exportDpi} DPI...") }
            val map = state.documents.associateBy { it.id }
            val res = when (format) {
                ExportFormat.PDF -> exportAndPrintManager.exportPdf(state.combineResult, state.config, map)
                ExportFormat.JPG, ExportFormat.PNG -> exportAndPrintManager.exportRaster(format, state.combineResult, state.config, map)
            }
            if (res.isSuccess) {
                val outcome = res.getOrThrow()
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        lastExportOutcome = outcome,
                        snackbarMessage = "Exported: ${outcome.savedLocationDescription}"
                    )
                }
                saveDocumentProject("${format.label} — ${state.documents.size} doc(s)", asRecentPrint = true)
                onShareReady?.invoke(exportAndPrintManager.buildShareIntent(outcome))
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        snackbarMessage = res.exceptionOrNull()?.message ?: "Export failed."
                    )
                }
            }
        }
    }

    fun printNow(activity: Activity?, printSettings: PrintSettings? = null) {
        val state = _uiState.value
        if (!state.combineResult.isValid || state.combineResult.totalPages <= 0) {
            postMessage(state.combineResult.errorMessage ?: "Add documents before printing.")
            return
        }
        val map = state.documents.associateBy { it.id }
        if (activity == null) {
            postMessage(NO_ACTIVITY_PRINT_MESSAGE)
            return
        }
        val res = exportAndPrintManager.printCombinedDocuments(
            activity = activity,
            jobName = "SmartPrint_Docs_${state.documents.size}pages",
            result = state.combineResult,
            config = state.config,
            documentsById = map,
            printSettings = printSettings
        )
        if (res.isSuccess) {
            saveDocumentProject("Print — ${state.documents.size} doc(s) (${state.combineResult.totalPages} sheet)", asRecentPrint = true)
        } else {
            postMessage(printFailureMessage(res.exceptionOrNull()))
        }
    }

    private fun updateDocument(documentId: String, transform: (ScannedDocumentPage) -> ScannedDocumentPage) {
        _uiState.update { state ->
            val updated = state.documents.map { if (it.id == documentId) transform(it) else it }
            recomputeLayout(
                state.copy(documents = updated),
                keepManual = state.config.layoutMode == DocumentCombineLayoutMode.MANUAL
            )
        }
    }

    private fun updateSheetConfig(transform: (DocumentSheetConfig) -> DocumentSheetConfig) {
        _uiState.update { state ->
            val nextCfg = transform(state.config)
            recomputeLayout(
                state.copy(config = nextCfg),
                keepManual = nextCfg.layoutMode == DocumentCombineLayoutMode.MANUAL
            )
        }
    }

    private fun applyManualPlacements(
        newPlacements: List<DocumentPlacement>,
        selectId: String? = _uiState.value.selectedPlacementId
    ) {
        _uiState.update { state ->
            val manualCfg = state.config.copy(layoutMode = DocumentCombineLayoutMode.MANUAL)
            val result = DocumentCombinerEngine.arrangeDocuments(
                config = manualCfg,
                documents = state.documents,
                existingManualPlacements = newPlacements
            )
            state.copy(
                config = manualCfg,
                combineResult = result,
                selectedPlacementId = selectId?.takeIf { id -> result.placements.any { it.placementId == id } },
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    private fun recomputeLayout(
        state: DocumentScannerUiState,
        keepManual: Boolean
    ): DocumentScannerUiState {
        val result = DocumentCombinerEngine.arrangeDocuments(
            config = state.config,
            documents = state.documents,
            existingManualPlacements = if (keepManual) state.combineResult.placements else emptyList()
        )
        return state.copy(
            combineResult = result,
            selectedPlacementId = state.selectedPlacementId?.takeIf { id ->
                result.placements.any { it.placementId == id }
            },
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty()
        )
    }
}
