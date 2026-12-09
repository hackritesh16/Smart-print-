package com.example.data.local

import com.example.core.model.BorderMode
import com.example.core.model.CalibrationProfile
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PageMargins
import com.example.core.model.PageOrientation
import com.example.core.model.PaperSizePreset
import com.example.core.model.PhotoBorderSettings
import com.example.core.model.PhotoSizePreset
import com.example.core.model.PhotoSpacing
import com.example.core.model.PrintSheetConfig
import com.example.core.model.SavedPresetData
import com.example.core.model.SavedProjectData
import com.example.core.scanner.DocumentCombineLayoutMode
import com.example.core.scanner.DocumentPlacement
import com.example.core.scanner.DocumentPresetData
import com.example.core.scanner.DocumentProjectData
import com.example.core.scanner.DocumentSheetConfig
import com.example.core.scanner.ScannedDocumentPage
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SmartIdRepository(
    private val presetDao: PresetDao,
    private val projectDao: ProjectDao,
    private val calibrationDao: CalibrationDao,
    private val documentProjectDao: DocumentProjectDao? = null,
    private val documentPresetDao: DocumentPresetDao? = null
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val configAdapter = moshi.adapter(PrintSheetConfig::class.java)
    private val customerListType = Types.newParameterizedType(List::class.java, CustomerPhotoItem::class.java)
    private val customersAdapter = moshi.adapter<List<CustomerPhotoItem>>(customerListType)

    private val docConfigAdapter = moshi.adapter(DocumentSheetConfig::class.java)
    private val docListType = Types.newParameterizedType(List::class.java, ScannedDocumentPage::class.java)
    private val docsAdapter = moshi.adapter<List<ScannedDocumentPage>>(docListType)
    private val placementListType = Types.newParameterizedType(List::class.java, DocumentPlacement::class.java)
    private val placementsAdapter = moshi.adapter<List<DocumentPlacement>>(placementListType)

    val presets: Flow<List<SavedPresetData>> = presetDao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            val cfg = runCatching { configAdapter.fromJson(entity.configJson) }.getOrNull()
                ?: return@mapNotNull null
            SavedPresetData(entity.id, entity.name, cfg, entity.updatedAt)
        }
    }

    val projects: Flow<List<SavedProjectData>> = projectDao.observeAll().map { entities ->
        entities.mapNotNull { mapProject(it) }
    }

    val calibrations: Flow<List<CalibrationProfile>> = calibrationDao.observeAll().map { entities ->
        entities.map { e ->
            CalibrationProfile(
                id = e.id,
                printerName = e.printerName,
                referenceLengthMm = e.referenceLengthMm,
                measuredXMm = e.measuredXMm,
                measuredYMm = e.measuredYMm,
                offsetXMm = e.offsetXMm,
                offsetYMm = e.offsetYMm,
                isActive = e.isActive
            )
        }
    }

    val documentProjects: Flow<List<DocumentProjectData>>? = documentProjectDao?.observeAll()?.map { list ->
        list.mapNotNull { entity ->
            val cfg = runCatching { docConfigAdapter.fromJson(entity.configJson) }.getOrNull() ?: return@mapNotNull null
            val docs = runCatching { docsAdapter.fromJson(entity.documentsJson) }.getOrNull() ?: emptyList()
            val placements = runCatching { placementsAdapter.fromJson(entity.placementsJson) }.getOrNull() ?: emptyList()
            DocumentProjectData(
                id = entity.id,
                name = entity.name,
                config = cfg,
                documents = docs,
                placements = placements,
                totalPages = entity.totalPages,
                isRecentPrint = entity.isRecentPrint,
                updatedAt = entity.updatedAt
            )
        }
    }

    val documentPresets: Flow<List<DocumentPresetData>>? = documentPresetDao?.observeAll()?.map { list ->
        list.mapNotNull { entity ->
            val cfg = runCatching { docConfigAdapter.fromJson(entity.configJson) }.getOrNull() ?: return@mapNotNull null
            DocumentPresetData(entity.id, entity.name, cfg, entity.updatedAt)
        }
    }

    private fun mapProject(entity: ProjectEntity): SavedProjectData? {
        val cfg = runCatching { configAdapter.fromJson(entity.configJson) }.getOrNull() ?: return null
        val customers = runCatching { customersAdapter.fromJson(entity.customersJson) }.getOrNull() ?: emptyList()
        return SavedProjectData(
            id = entity.id,
            name = entity.name,
            config = cfg,
            customers = customers,
            isShopMode = entity.isShopMode,
            totalPages = entity.totalPages,
            totalCopies = entity.totalCopies,
            isRecentPrint = entity.isRecentPrint,
            updatedAt = entity.updatedAt
        )
    }

    suspend fun ensureDefaultsSeeded() {
        if (presetDao.count() == 0) {
            savePreset(
                SavedPresetData(
                    name = "4×6 Studio — 35×45 mm Passport",
                    config = PrintSheetConfig(
                        photoPresetId = PhotoSizePreset.PASSPORT_35X45.id,
                        photoWidthMm = 35.0,
                        photoHeightMm = 45.0,
                        paperPresetId = PaperSizePreset.PHOTO_4X6.id,
                        paperWidthMm = PaperSizePreset.PHOTO_4X6.widthMm,
                        paperHeightMm = PaperSizePreset.PHOTO_4X6.heightMm,
                        orientation = PageOrientation.LANDSCAPE,
                        margins = PageMargins(5.0, 5.0, 5.0, 5.0, linked = true),
                        spacing = PhotoSpacing(2.0, 2.0, linked = true, autoSpacing = false),
                        border = PhotoBorderSettings(enabled = true, thicknessMm = 0.4, mode = BorderMode.INSIDE)
                    )
                )
            )
            savePreset(
                SavedPresetData(
                    name = "US Visa 2×2 in on 4×6 Photo",
                    config = PrintSheetConfig(
                        photoPresetId = PhotoSizePreset.US_2X2_IN.id,
                        photoWidthMm = 50.8,
                        photoHeightMm = 50.8,
                        paperPresetId = PaperSizePreset.PHOTO_4X6.id,
                        paperWidthMm = PaperSizePreset.PHOTO_4X6.widthMm,
                        paperHeightMm = PaperSizePreset.PHOTO_4X6.heightMm,
                        orientation = PageOrientation.LANDSCAPE,
                        margins = PageMargins(4.0, 4.0, 4.0, 4.0, linked = true),
                        spacing = PhotoSpacing(2.0, 2.0, linked = true, autoSpacing = false),
                        border = PhotoBorderSettings(enabled = true, thicknessMm = 0.4, mode = BorderMode.INSIDE)
                    )
                )
            )
            savePreset(
                SavedPresetData(
                    name = "A4 Bulk Shop Sheet (35×45 mm)",
                    config = PrintSheetConfig(
                        photoPresetId = PhotoSizePreset.PASSPORT_35X45.id,
                        photoWidthMm = 35.0,
                        photoHeightMm = 45.0,
                        paperPresetId = PaperSizePreset.A4.id,
                        paperWidthMm = PaperSizePreset.A4.widthMm,
                        paperHeightMm = PaperSizePreset.A4.heightMm,
                        orientation = PageOrientation.PORTRAIT,
                        margins = PageMargins(6.0, 6.0, 6.0, 6.0, linked = true),
                        spacing = PhotoSpacing(2.5, 2.5, linked = true, autoSpacing = false),
                        border = PhotoBorderSettings(enabled = true, thicknessMm = 0.4, mode = BorderMode.INSIDE)
                    )
                )
            )
        }
        if (calibrationDao.count() == 0) {
            saveCalibration(
                CalibrationProfile(
                    printerName = "Brother DCP-T730DW",
                    referenceLengthMm = 100.0,
                    measuredXMm = 100.0,
                    measuredYMm = 100.0,
                    offsetXMm = 0.0,
                    offsetYMm = 0.0,
                    isActive = true
                )
            )
        }
        if (documentPresetDao != null && documentPresetDao.count() == 0) {
            saveDocumentPreset(
                DocumentPresetData(
                    name = "A4 Portrait — 2 Pages Top & Bottom",
                    config = DocumentSheetConfig(
                        paperPresetId = PaperSizePreset.A4.id,
                        paperWidthMm = 210.0,
                        paperHeightMm = 297.0,
                        orientation = PageOrientation.PORTRAIT,
                        margins = PageMargins(8.0, 8.0, 8.0, 8.0, linked = true),
                        gapMm = 6.0,
                        layoutMode = DocumentCombineLayoutMode.TOP_BOTTOM
                    )
                )
            )
            saveDocumentPreset(
                DocumentPresetData(
                    name = "A4 Landscape — 2 Pages Side by Side",
                    config = DocumentSheetConfig(
                        paperPresetId = PaperSizePreset.A4.id,
                        paperWidthMm = 210.0,
                        paperHeightMm = 297.0,
                        orientation = PageOrientation.LANDSCAPE,
                        margins = PageMargins(8.0, 8.0, 8.0, 8.0, linked = true),
                        gapMm = 6.0,
                        layoutMode = DocumentCombineLayoutMode.SIDE_BY_SIDE
                    )
                )
            )
        }
    }

    suspend fun savePreset(preset: SavedPresetData): Long = presetDao.upsert(
        PresetEntity(preset.id, preset.name.trim(), configAdapter.toJson(preset.config), System.currentTimeMillis())
    )

    suspend fun deletePreset(id: Long) = presetDao.deleteById(id)

    suspend fun saveProject(project: SavedProjectData): Long = projectDao.upsert(
        ProjectEntity(
            id = project.id,
            name = project.name.trim(),
            configJson = configAdapter.toJson(project.config),
            customersJson = customersAdapter.toJson(project.customers),
            isShopMode = project.isShopMode,
            totalPages = project.totalPages,
            totalCopies = project.totalCopies,
            isRecentPrint = project.isRecentPrint,
            updatedAt = System.currentTimeMillis()
        )
    )

    suspend fun deleteProject(id: Long) = projectDao.deleteById(id)
    suspend fun clearRecentHistory() = projectDao.clearRecentHistory()

    suspend fun saveCalibration(profile: CalibrationProfile): Long {
        if (profile.isActive) calibrationDao.clearActive()
        return calibrationDao.upsert(
            CalibrationEntity(
                id = profile.id,
                printerName = profile.printerName.trim(),
                referenceLengthMm = profile.referenceLengthMm,
                measuredXMm = profile.measuredXMm,
                measuredYMm = profile.measuredYMm,
                offsetXMm = profile.offsetXMm,
                offsetYMm = profile.offsetYMm,
                isActive = profile.isActive
            )
        )
    }

    suspend fun activateCalibration(id: Long) {
        calibrationDao.clearActive()
        calibrationDao.setActive(id)
    }

    suspend fun deleteCalibration(id: Long) = calibrationDao.deleteById(id)

    // Document Combine Projects & Presets
    suspend fun saveDocumentProject(project: DocumentProjectData): Long {
        val dao = documentProjectDao ?: return 0L
        return dao.upsert(
            DocumentProjectEntity(
                id = project.id,
                name = project.name.trim(),
                configJson = docConfigAdapter.toJson(project.config),
                documentsJson = docsAdapter.toJson(project.documents),
                placementsJson = placementsAdapter.toJson(project.placements),
                totalPages = project.totalPages,
                isRecentPrint = project.isRecentPrint,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun renameDocumentProject(id: Long, newName: String) {
        documentProjectDao?.renameById(id, newName.trim())
    }

    suspend fun deleteDocumentProject(id: Long) {
        documentProjectDao?.deleteById(id)
    }

    suspend fun clearDocumentRecentHistory() {
        documentProjectDao?.clearRecentHistory()
    }

    suspend fun saveDocumentPreset(preset: DocumentPresetData): Long {
        val dao = documentPresetDao ?: return 0L
        return dao.upsert(
            DocumentPresetEntity(
                id = preset.id,
                name = preset.name.trim(),
                configJson = docConfigAdapter.toJson(preset.config),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteDocumentPreset(id: Long) {
        documentPresetDao?.deleteById(id)
    }
}
