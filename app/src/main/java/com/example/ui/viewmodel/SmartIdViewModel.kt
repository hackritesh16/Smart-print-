package com.example.ui.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.export.ExportFormat
import com.example.core.export.ExportOutcome
import com.example.core.export.SheetExportManager
import com.example.core.export.SheetPrintManager
import com.example.core.imaging.ImageImportManager
import com.example.core.imaging.PhotoEditProcessor
import com.example.core.layout.PrintLayoutEngine
import com.example.core.layout.SheetLayoutResult
import com.example.core.model.BorderMode
import com.example.core.model.CalibrationProfile
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.CuttingGuideSettings
import com.example.core.model.EffectiveDpiReport
import com.example.core.model.PageMargins
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PhotoBorderSettings
import com.example.core.model.PhotoEditParams
import com.example.core.model.PhotoSizePreset
import com.example.core.model.PhotoSpacing
import com.example.core.model.PrintSheetConfig
import com.example.core.print.PrintSettings
import com.example.core.model.SavedPresetData
import com.example.core.model.SavedProjectData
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

data class SmartIdUiState(
    val config: PrintSheetConfig = PrintSheetConfig(),
    val customers: List<CustomerPhotoItem> = emptyList(),
    val activeCustomerId: String? = null,
    val isShopMode: Boolean = false,
    val currentProjectId: Long = 0L,
    val currentProjectName: String = "",
    val layout: SheetLayoutResult = PrintLayoutEngine.calculateLayout(PrintSheetConfig(), emptyList()),
    val dpiReports: Map<String, EffectiveDpiReport> = emptyMap(),
    val presets: List<SavedPresetData> = emptyList(),
    val projects: List<SavedProjectData> = emptyList(),
    val calibrations: List<CalibrationProfile> = emptyList(),
    val isBusy: Boolean = false,
    val busyMessage: String? = null,
    val snackbarMessage: String? = null,
    val lastExportOutcome: ExportOutcome? = null,
    val showRulerInPreview: Boolean = true,
    val darkThemeOverride: Boolean? = null
) {
    val activeCustomer: CustomerPhotoItem?
        get() = customers.firstOrNull { it.id == activeCustomerId } ?: customers.firstOrNull()

    val activeCalibration: CalibrationProfile?
        get() = calibrations.firstOrNull { it.isActive } ?: calibrations.firstOrNull()

    val totalRequestedCopies: Int
        get() = customers.sumOf { it.copies }

    val savedProjectsList: List<SavedProjectData>
        get() = projects.filter { !it.isRecentPrint }

    val recentPrintsList: List<SavedProjectData>
        get() = projects.filter { it.isRecentPrint }
}

class SmartIdViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SmartIdDatabase.getInstance(application)
    private val repository = SmartIdRepository(
        presetDao = db.presetDao(),
        projectDao = db.projectDao(),
        calibrationDao = db.calibrationDao()
    )
    val imageImportManager = ImageImportManager(application)
    val exportManager = SheetExportManager(application)
    val printManager = SheetPrintManager(application)

    private val _uiState = MutableStateFlow(SmartIdUiState())
    val uiState: StateFlow<SmartIdUiState> = _uiState.asStateFlow()

    private var pendingCameraFile: File? = null

    init {
        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
        }
        viewModelScope.launch {
            repository.presets.collect { list ->
                _uiState.update { it.copy(presets = list) }
            }
        }
        viewModelScope.launch {
            repository.projects.collect { list ->
                _uiState.update { it.copy(projects = list) }
            }
        }
        viewModelScope.launch {
            repository.calibrations.collect { list ->
                _uiState.update { it.copy(calibrations = list) }
            }
        }
    }

    fun toggleDarkTheme(currentlyDark: Boolean) {
        _uiState.update { it.copy(darkThemeOverride = !currentlyDark) }
    }

    fun togglePreviewRuler() {
        _uiState.update { it.copy(showRulerInPreview = !it.showRulerInPreview) }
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

    fun onCameraCaptured(
        success: Boolean,
        replaceActive: Boolean = false,
        asShopMode: Boolean = false,
        onImported: (() -> Unit)? = null
    ) {
        val file = pendingCameraFile
        pendingCameraFile = null
        if (!success || file == null || !file.exists()) {
            return
        }
        importPhotoUris(
            uris = listOf(Uri.fromFile(file)),
            replaceActive = replaceActive,
            asShopMode = asShopMode,
            onImported = onImported
        )
    }

    fun importPhotoUris(
        uris: List<Uri>,
        replaceActive: Boolean = false,
        asShopMode: Boolean = false,
        onImported: (() -> Unit)? = null
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Importing photos at full quality...") }
            val imported = mutableListOf<CustomerPhotoItem>()
            var failCount = 0

            val currentList = _uiState.value.customers
            var customerIndex = if (replaceActive) 1 else (currentList.size + 1)

            for (uri in uris) {
                val res = imageImportManager.importFromUri(uri)
                if (res.isSuccess) {
                    val data = res.getOrThrow()
                    val defaultCopies = if (asShopMode || uris.size > 1) 4 else 8
                    val cfg = _uiState.value.config
                    val targetAspect = (cfg.photoWidthMm / cfg.photoHeightMm).toFloat()

                    // Offline auto face-centering suggestion (preserves facial features)
                    val faceSuggestion = PhotoEditProcessor.detectAndSuggestFaceCentering(
                        filePath = data.localFilePath,
                        targetAspect = targetAspect
                    )

                    val editParams = if (faceSuggestion.detected) {
                        PhotoEditParams(
                            zoom = faceSuggestion.suggestedZoom,
                            panX = faceSuggestion.suggestedPanX,
                            panY = faceSuggestion.suggestedPanY,
                            autoFaceCenteringEnabled = true,
                            faceDetected = true
                        )
                    } else {
                        PhotoEditParams(autoFaceCenteringEnabled = true, faceDetected = false)
                    }

                    imported.add(
                        CustomerPhotoItem(
                            label = "Customer ${customerIndex++}",
                            imagePath = data.localFilePath,
                            originalWidthPx = data.widthPx,
                            originalHeightPx = data.heightPx,
                            copies = defaultCopies,
                            customPhotoPresetId = cfg.photoPresetId,
                            customWidthMm = cfg.photoWidthMm,
                            customHeightMm = cfg.photoHeightMm,
                            editParams = editParams
                        )
                    )
                } else {
                    failCount++
                }
            }

            if (imported.isNotEmpty()) {
                _uiState.update { state ->
                    val newCustomers = when {
                        replaceActive && state.activeCustomerId != null -> {
                            val replacement = imported.first()
                            state.customers.map { existing ->
                                if (existing.id == state.activeCustomerId) {
                                    replacement.copy(
                                        id = existing.id,
                                        label = existing.label,
                                        copies = existing.copies,
                                        useCustomSize = existing.useCustomSize,
                                        customPhotoPresetId = existing.customPhotoPresetId,
                                        customWidthMm = existing.customWidthMm,
                                        customHeightMm = existing.customHeightMm
                                    )
                                } else existing
                            }
                        }
                        asShopMode || state.isShopMode || uris.size > 1 -> {
                            state.customers + imported
                        }
                        else -> {
                            listOf(imported.first())
                        }
                    }

                    val shopModeActive = asShopMode || newCustomers.size > 1
                    val selectedId = if (replaceActive) {
                        state.activeCustomerId ?: newCustomers.firstOrNull()?.id
                    } else {
                        imported.last().id
                    }

                    recomputeState(
                        state.copy(
                            customers = newCustomers,
                            activeCustomerId = selectedId,
                            isShopMode = shopModeActive,
                            isBusy = false,
                            busyMessage = null,
                            snackbarMessage = if (failCount > 0) {
                                "Imported ${imported.size} photo(s); $failCount could not be read."
                            } else if (imported.size == 1 && imported.first().editParams.faceDetected) {
                                "Photo imported & face auto-centered."
                            } else {
                                "Imported ${imported.size} photo(s) offline."
                            }
                        )
                    )
                }
                onImported?.invoke()
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        snackbarMessage = "Could not import image. Please choose a valid JPEG, PNG, or WebP photo."
                    )
                }
            }
        }
    }

    fun selectCustomer(customerId: String) {
        _uiState.update { it.copy(activeCustomerId = customerId) }
    }

    fun removeCustomer(customerId: String) {
        _uiState.update { state ->
            val removed = state.customers.firstOrNull { it.id == customerId }
            val remaining = state.customers.filterNot { it.id == customerId }
            if (removed != null) {
                // Only delete file if not referenced by saved projects
                val referenced = state.projects.flatMap { it.customers }.map { it.imagePath }.toSet()
                if (removed.imagePath !in referenced) {
                    imageImportManager.deleteLocalPhoto(removed.imagePath)
                }
            }
            val nextActive = if (state.activeCustomerId == customerId) {
                remaining.firstOrNull()?.id
            } else {
                state.activeCustomerId
            }
            recomputeState(
                state.copy(
                    customers = remaining,
                    activeCustomerId = nextActive,
                    isShopMode = remaining.size > 1
                )
            )
        }
    }

    fun updateCustomerLabel(customerId: String, label: String) {
        _uiState.update { state ->
            val updated = state.customers.map {
                if (it.id == customerId) it.copy(label = label) else it
            }
            recomputeState(state.copy(customers = updated))
        }
    }

    fun updateCustomerCopies(customerId: String, copies: Int) {
        val clamped = copies.coerceIn(1, 100)
        _uiState.update { state ->
            val updated = state.customers.map {
                if (it.id == customerId) it.copy(copies = clamped) else it
            }
            recomputeState(state.copy(customers = updated))
        }
    }

    fun updateActiveCopies(copies: Int) {
        val targetId = _uiState.value.activeCustomer?.id ?: return
        updateCustomerCopies(targetId, copies)
    }

    fun updateCustomerCustomSize(
        customerId: String,
        useCustomSize: Boolean,
        presetId: String? = null,
        widthMm: Double? = null,
        heightMm: Double? = null
    ) {
        _uiState.update { state ->
            val updated = state.customers.map { item ->
                if (item.id == customerId) {
                    item.copy(
                        useCustomSize = useCustomSize,
                        customPhotoPresetId = presetId ?: item.customPhotoPresetId,
                        customWidthMm = widthMm ?: item.customWidthMm,
                        customHeightMm = heightMm ?: item.customHeightMm
                    )
                } else item
            }
            recomputeState(state.copy(customers = updated))
        }
    }

    fun updatePhotoPreset(preset: PhotoSizePreset) {
        updateConfig { cfg ->
            if (preset == PhotoSizePreset.CUSTOM) {
                cfg.copy(photoPresetId = preset.id)
            } else {
                cfg.copy(
                    photoPresetId = preset.id,
                    photoWidthMm = preset.widthMm,
                    photoHeightMm = preset.heightMm
                )
            }
        }
    }

    fun updateCustomPhotoDimensions(widthMm: Double, heightMm: Double) {
        updateConfig { cfg ->
            cfg.copy(
                photoPresetId = PhotoSizePreset.CUSTOM.id,
                photoWidthMm = widthMm,
                photoHeightMm = heightMm
            )
        }
    }

    fun updatePaperPreset(preset: PaperSizePreset) {
        updateConfig { cfg ->
            if (preset == PaperSizePreset.CUSTOM) {
                cfg.copy(paperPresetId = preset.id)
            } else {
                cfg.copy(
                    paperPresetId = preset.id,
                    paperWidthMm = preset.widthMm,
                    paperHeightMm = preset.heightMm
                )
            }
        }
    }

    fun updateCustomPaperDimensions(widthMm: Double, heightMm: Double) {
        updateConfig { cfg ->
            cfg.copy(
                paperPresetId = PaperSizePreset.CUSTOM.id,
                paperWidthMm = widthMm,
                paperHeightMm = heightMm
            )
        }
    }

    fun updateOrientation(orientation: PageOrientation) {
        updateConfig { it.copy(orientation = orientation) }
    }

    fun applyRecommendedOrientation() {
        val rec = _uiState.value.layout.orientationRecommendation?.recommended ?: return
        updateOrientation(rec)
    }

    fun updateDisplayUnit(unit: PhysicalUnit) {
        updateConfig { it.copy(displayUnit = unit) }
    }

    fun updateMargins(transform: (PageMargins) -> PageMargins) {
        updateConfig { cfg -> cfg.copy(margins = transform(cfg.margins)) }
    }

    fun resetMargins() {
        updateConfig { it.copy(margins = PageMargins.DEFAULT) }
    }

    fun updateSpacing(transform: (PhotoSpacing) -> PhotoSpacing) {
        updateConfig { cfg -> cfg.copy(spacing = transform(cfg.spacing)) }
    }

    fun updateBorder(transform: (PhotoBorderSettings) -> PhotoBorderSettings) {
        updateConfig { cfg -> cfg.copy(border = transform(cfg.border)) }
    }

    fun updateCuttingGuides(transform: (CuttingGuideSettings) -> CuttingGuideSettings) {
        updateConfig { cfg -> cfg.copy(cuttingGuides = transform(cfg.cuttingGuides)) }
    }

    fun resetCuttingGuides() {
        updateConfig { it.copy(cuttingGuides = CuttingGuideSettings.DEFAULT) }
    }

    fun setAllowSpaceSavingRotation(enabled: Boolean) {
        updateConfig { it.copy(allowSpaceSavingRotation = enabled) }
    }

    fun updateCustomerEditParams(customerId: String, transform: (PhotoEditParams) -> PhotoEditParams) {
        _uiState.update { state ->
            val updated = state.customers.map { item ->
                if (item.id == customerId) {
                    item.copy(editParams = transform(item.editParams))
                } else item
            }
            recomputeState(state.copy(customers = updated))
        }
    }

    fun runAutoFaceCentering(customerId: String) {
        val state = _uiState.value
        val customer = state.customers.firstOrNull { it.id == customerId } ?: return
        val w = if (customer.useCustomSize) customer.customWidthMm else state.config.photoWidthMm
        val h = if (customer.useCustomSize) customer.customHeightMm else state.config.photoHeightMm
        val aspect = (w / h).toFloat()

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Detecting face framing...") }
            val suggestion = PhotoEditProcessor.detectAndSuggestFaceCentering(
                filePath = customer.imagePath,
                targetAspect = aspect
            )
            _uiState.update { current ->
                val updated = current.customers.map { item ->
                    if (item.id == customerId && suggestion.detected) {
                        item.copy(
                            editParams = item.editParams.copy(
                                zoom = suggestion.suggestedZoom,
                                panX = suggestion.suggestedPanX,
                                panY = suggestion.suggestedPanY,
                                autoFaceCenteringEnabled = true,
                                faceDetected = true
                            )
                        )
                    } else item
                }
                recomputeState(
                    current.copy(
                        customers = updated,
                        isBusy = false,
                        busyMessage = null,
                        snackbarMessage = suggestion.message
                    )
                )
            }
        }
    }

    fun resetCustomerEdits(customerId: String) {
        updateCustomerEditParams(customerId) { PhotoEditParams(autoFaceCenteringEnabled = it.autoFaceCenteringEnabled) }
        postMessage("Photo edits reset to original.")
    }

    // Presets
    fun applyPreset(preset: SavedPresetData) {
        _uiState.update { state ->
            recomputeState(
                state.copy(
                    config = preset.config,
                    snackbarMessage = "Loaded preset: ${preset.name}"
                )
            )
        }
    }

    fun saveCurrentAsPreset(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.savePreset(
                SavedPresetData(
                    name = name.trim(),
                    config = _uiState.value.config
                )
            )
            postMessage("Preset \"$name\" saved.")
        }
    }

    fun deletePreset(id: Long) {
        viewModelScope.launch {
            repository.deletePreset(id)
            postMessage("Preset deleted.")
        }
    }

    // Projects & History
    fun saveCurrentProject(name: String, asRecentPrint: Boolean = false) {
        val state = _uiState.value
        if (state.customers.isEmpty()) {
            postMessage("Import at least one photo before saving.")
            return
        }
        val projectTitle = name.ifBlank {
            val stamp = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date())
            if (state.isShopMode) "Shop Batch — $stamp" else "ID Sheet — $stamp"
        }
        viewModelScope.launch {
            val savedId = repository.saveProject(
                SavedProjectData(
                    id = if (asRecentPrint) 0L else state.currentProjectId,
                    name = projectTitle,
                    config = state.config,
                    customers = state.customers,
                    isShopMode = state.isShopMode,
                    totalPages = state.layout.totalPages,
                    totalCopies = state.layout.totalCopiesPlaced,
                    isRecentPrint = asRecentPrint
                )
            )
            if (!asRecentPrint) {
                _uiState.update {
                    it.copy(
                        currentProjectId = savedId,
                        currentProjectName = projectTitle,
                        snackbarMessage = "Project \"$projectTitle\" saved offline."
                    )
                }
            }
        }
    }

    fun openProject(project: SavedProjectData) {
        // Filter out customers whose local image files were deleted
        val validCustomers = project.customers.filter { File(it.imagePath).exists() }
        _uiState.update { state ->
            recomputeState(
                state.copy(
                    config = project.config,
                    customers = validCustomers,
                    activeCustomerId = validCustomers.firstOrNull()?.id,
                    isShopMode = project.isShopMode || validCustomers.size > 1,
                    currentProjectId = if (project.isRecentPrint) 0L else project.id,
                    currentProjectName = project.name,
                    snackbarMessage = if (validCustomers.size < project.customers.size) {
                        "Opened \"${project.name}\" (some deleted photo files were omitted)."
                    } else {
                        "Loaded \"${project.name}\"."
                    }
                )
            )
        }
    }

    fun duplicateProject(project: SavedProjectData) {
        viewModelScope.launch {
            repository.saveProject(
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

    fun deleteProject(project: SavedProjectData, deletePhotoFiles: Boolean = false) {
        viewModelScope.launch {
            repository.deleteProject(project.id)
            if (deletePhotoFiles) {
                project.customers.forEach { imageImportManager.deleteLocalPhoto(it.imagePath) }
            }
            postMessage("Deleted \"${project.name}\".")
        }
    }

    fun clearRecentHistory() {
        viewModelScope.launch {
            repository.clearRecentHistory()
            postMessage("Recent print history cleared.")
        }
    }

    // Calibration
    fun saveCalibration(profile: CalibrationProfile) {
        viewModelScope.launch {
            repository.saveCalibration(profile)
            postMessage("Calibration saved for ${profile.printerName}.")
        }
    }

    fun activateCalibration(id: Long) {
        viewModelScope.launch {
            repository.activateCalibration(id)
        }
    }

    /** Returns the failure text, or null when the print dialog was requested successfully. */
    fun printCalibrationSheet(activity: Activity?): String? {
        if (activity == null) return NO_ACTIVITY_PRINT_MESSAGE.also(::postMessage)
        val state = _uiState.value
        val calib = state.activeCalibration ?: CalibrationProfile()
        val error = printManager.printCalibrationSheet(activity, state.config, calib).exceptionOrNull()
            ?: return null
        return printFailureMessage(error).also(::postMessage)
    }

    // Export & Print
    fun exportSheet(format: ExportFormat, onShareIntentReady: ((Intent) -> Unit)? = null) {
        val state = _uiState.value
        if (!state.layout.isValid || state.layout.pages.isEmpty()) {
            postMessage(state.layout.errorMessage ?: "Add a photo before exporting.")
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isBusy = true, busyMessage = "Generating ${format.label} (${state.layout.totalPages} page(s))...")
            }
            val map = state.customers.associateBy { it.id }
            val result = when (format) {
                ExportFormat.PDF -> exportManager.exportPdf(
                    layout = state.layout,
                    config = state.config,
                    customersById = map,
                    calibration = state.activeCalibration
                )
                ExportFormat.JPG, ExportFormat.PNG -> exportManager.exportRasterImages(
                    format = format,
                    layout = state.layout,
                    config = state.config,
                    customersById = map,
                    calibration = state.activeCalibration
                )
            }
            if (result.isSuccess) {
                val outcome = result.getOrThrow()
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        lastExportOutcome = outcome,
                        snackbarMessage = "Exported: ${outcome.savedLocationDescription}"
                    )
                }
                saveCurrentProject(
                    name = "${format.label} — ${state.layout.totalCopiesPlaced} copies",
                    asRecentPrint = true
                )
                if (onShareIntentReady != null) {
                    onShareIntentReady(exportManager.buildShareIntent(outcome))
                }
            } else {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        busyMessage = null,
                        snackbarMessage = result.exceptionOrNull()?.message ?: "Export failed."
                    )
                }
            }
        }
    }

    fun printNow(activity: Activity?, printSettings: PrintSettings? = null) {
        val state = _uiState.value
        if (!state.layout.isValid || state.layout.pages.isEmpty()) {
            postMessage(state.layout.errorMessage ?: "Add a photo before printing.")
            return
        }
        val jobName = "SmartIDPrint_${state.layout.totalCopiesPlaced}x_${state.config.photoWidthMm.toInt()}x${state.config.photoHeightMm.toInt()}mm"
        val map = state.customers.associateBy { it.id }
        if (activity == null) {
            postMessage(NO_ACTIVITY_PRINT_MESSAGE)
            return
        }
        val result = printManager.printSheet(
            activity = activity,
            jobName = jobName,
            layout = state.layout,
            config = state.config,
            customersById = map,
            calibration = state.activeCalibration,
            printSettings = printSettings
        )
        if (result.isSuccess) {
            saveCurrentProject(
                name = "Print Job — ${state.layout.totalCopiesPlaced} copies (${state.layout.totalPages} pg)",
                asRecentPrint = true
            )
        } else {
            postMessage(printFailureMessage(result.exceptionOrNull()))
        }
    }

    fun startFreshSingleMode() {
        _uiState.update { state ->
            recomputeState(
                state.copy(
                    isShopMode = false,
                    currentProjectId = 0L,
                    currentProjectName = ""
                )
            )
        }
    }

    fun enableShopMode() {
        _uiState.update { it.copy(isShopMode = true) }
    }

    private fun updateConfig(transform: (PrintSheetConfig) -> PrintSheetConfig) {
        _uiState.update { state ->
            recomputeState(state.copy(config = transform(state.config)))
        }
    }

    private fun recomputeState(state: SmartIdUiState): SmartIdUiState {
        val layout = PrintLayoutEngine.calculateLayout(state.config, state.customers)
        val dpiMap = state.customers.associate { customer ->
            val w = if (customer.useCustomSize) customer.customWidthMm else state.config.photoWidthMm
            val h = if (customer.useCustomSize) customer.customHeightMm else state.config.photoHeightMm
            customer.id to ImageImportManager.calculateEffectiveDpi(
                sourceWidthPx = customer.originalWidthPx,
                sourceHeightPx = customer.originalHeightPx,
                targetWidthMm = w,
                targetHeightMm = h,
                zoom = customer.editParams.zoom
            )
        }
        return state.copy(layout = layout, dpiReports = dpiMap)
    }
}
