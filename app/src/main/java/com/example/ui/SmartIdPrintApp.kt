package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.model.CalibrationProfile
import com.example.ui.screens.CalibrationDialog
import com.example.ui.screens.DocCombineEditorScreen
import com.example.ui.screens.DocImportScreen
import com.example.ui.screens.DocPreviewPrintScreen
import com.example.ui.screens.DocScanEnhanceScreen
import com.example.ui.screens.ExportPrintScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.PrintSettingsScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.ShopModeScreen
import com.example.ui.theme.SmartIdPrintTheme
import com.example.ui.viewmodel.DocumentScannerViewModel
import com.example.ui.viewmodel.PrintSettingsViewModel
import com.example.ui.viewmodel.SmartIdViewModel

object Routes {
    const val HOME = "home"
    const val SETUP = "setup"
    const val PREVIEW = "preview"
    const val EXPORT = "export"
    const val PRINT_SETTINGS = "print_settings"
    const val SHOP_MODE = "shop_mode"
    const val EDITOR = "editor/{customerId}"
    const val DOC_IMPORT = "doc_import"
    const val DOC_SCAN_ENHANCE = "doc_scan_enhance"
    const val DOC_COMBINE = "doc_combine"
    const val DOC_PREVIEW_PRINT = "doc_preview_print"
    fun editorRoute(customerId: String) = "editor/$customerId"
}

private enum class ImportTarget {
    SINGLE_FRESH,
    ADD_MORE,
    REPLACE_ACTIVE,
    SHOP_MODE
}

@Composable
fun SmartIdPrintApp(
    viewModel: SmartIdViewModel,
    docViewModel: DocumentScannerViewModel,
    incomingSharedUris: List<Uri>,
    onIncomingSharedHandled: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val docUiState by docViewModel.uiState.collectAsStateWithLifecycle()
    val printSettingsViewModel: PrintSettingsViewModel = viewModel()
    val printSettings by printSettingsViewModel.settings.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current
    val uiPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("smart_print_ui_prefs", Context.MODE_PRIVATE)
    }
    val persistedDark = remember(uiPrefs) {
        if (uiPrefs.contains("dark_theme")) uiPrefs.getBoolean("dark_theme", true) else true
    }
    val isDark = uiState.darkThemeOverride ?: persistedDark
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingImportTarget by remember { mutableStateOf(ImportTarget.SINGLE_FRESH) }
    var pendingReplaceDocId by remember { mutableStateOf<String?>(null) }
    var showCalibrationDialog by remember { mutableStateOf(false) }

    // Show snackbars from Passport ViewModel
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Show snackbars from Document Scanner ViewModel
    LaunchedEffect(docUiState.snackbarMessage) {
        val msg = docUiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            docViewModel.consumeSnackbar()
        }
    }

    // Handle WhatsApp / external app shared photos
    LaunchedEffect(incomingSharedUris) {
        if (incomingSharedUris.isNotEmpty()) {
            val isMulti = incomingSharedUris.size > 1
            viewModel.importPhotoUris(
                uris = incomingSharedUris,
                replaceActive = false,
                asShopMode = isMulti
            ) {
                val dest = if (isMulti) Routes.SHOP_MODE else Routes.SETUP
                navController.navigate(dest) {
                    launchSingleTop = true
                }
            }
            onIncomingSharedHandled()
        }
    }

    fun handleImportedUris(uris: List<Uri>, target: ImportTarget) {
        if (uris.isEmpty()) return
        val replace = target == ImportTarget.REPLACE_ACTIVE
        val asShop = target == ImportTarget.SHOP_MODE || target == ImportTarget.ADD_MORE || uris.size > 1
        if (target == ImportTarget.SINGLE_FRESH && uris.size == 1) {
            viewModel.startFreshSingleMode()
        }
        viewModel.importPhotoUris(
            uris = uris,
            replaceActive = replace,
            asShopMode = asShop
        ) {
            val currentRoute = navController.currentDestination?.route
            if (currentRoute == Routes.HOME) {
                val dest = if (target == ImportTarget.SHOP_MODE || uris.size > 1) Routes.SHOP_MODE else Routes.SETUP
                navController.navigate(dest) { launchSingleTop = true }
            }
        }
    }

    // Zero-permission Android Photo Picker (Single & Multiple)
    val singlePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handleImportedUris(listOf(uri), pendingImportTarget)
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) handleImportedUris(uris, pendingImportTarget)
    }

    // Zero-permission SAF Files Importer (JPEG, JPG, PNG, WebP)
    val filesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) handleImportedUris(uris, pendingImportTarget)
    }

    // Camera Capture Launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val replace = pendingImportTarget == ImportTarget.REPLACE_ACTIVE
        val asShop = pendingImportTarget == ImportTarget.SHOP_MODE || pendingImportTarget == ImportTarget.ADD_MORE
        viewModel.onCameraCaptured(
            success = success,
            replaceActive = replace,
            asShopMode = asShop
        ) {
            val currentRoute = navController.currentDestination?.route
            if (currentRoute == Routes.HOME) {
                val dest = if (pendingImportTarget == ImportTarget.SHOP_MODE) Routes.SHOP_MODE else Routes.SETUP
                navController.navigate(dest) { launchSingleTop = true }
            }
        }
    }

    // Runtime CAMERA Permission Launcher
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = viewModel.createCameraUri()
            cameraLauncher.launch(uri)
        } else {
            viewModel.postMessage("Camera permission denied. You can still import photos from Gallery or Files.")
        }
    }

    fun launchCamera(target: ImportTarget) {
        pendingImportTarget = target
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = viewModel.createCameraUri()
            cameraLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchGallery(target: ImportTarget, allowMultiple: Boolean) {
        pendingImportTarget = target
        val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (allowMultiple) {
            multiPhotoPicker.launch(req)
        } else {
            singlePhotoPicker.launch(req)
        }
    }

    fun launchFiles(target: ImportTarget) {
        pendingImportTarget = target
        filesPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
    }

    // Dedicated Zero-Permission Launchers for Document Scan & Combine
    val docSingleGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val replaceId = pendingReplaceDocId
        pendingReplaceDocId = null
        if (uri != null) {
            docViewModel.importDocumentUris(listOf(uri), replaceDocumentId = replaceId)
        }
    }

    val docMultiGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        pendingReplaceDocId = null
        if (uris.isNotEmpty()) {
            docViewModel.importDocumentUris(uris)
        }
    }

    val docFilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pendingReplaceDocId = null
        if (uris.isNotEmpty()) {
            docViewModel.importDocumentUris(uris)
        }
    }

    val docCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val replaceId = pendingReplaceDocId
        pendingReplaceDocId = null
        docViewModel.onCameraCaptured(success = success, replaceDocumentId = replaceId)
    }

    val docCameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = docViewModel.createCameraUri()
            docCameraLauncher.launch(uri)
        } else {
            docViewModel.postMessage("Camera permission denied. You can import documents from Gallery or Files.")
        }
    }

    fun launchDocCamera(replaceId: String? = null) {
        pendingReplaceDocId = replaceId
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = docViewModel.createCameraUri()
            docCameraLauncher.launch(uri)
        } else {
            docCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun launchDocGallery(replaceId: String? = null) {
        pendingReplaceDocId = replaceId
        val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (replaceId != null) {
            docSingleGalleryPicker.launch(req)
        } else {
            docMultiGalleryPicker.launch(req)
        }
    }

    fun launchDocFiles() {
        pendingReplaceDocId = null
        docFilesPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
    }

    fun launchShareIntent(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure {
            viewModel.postMessage("No compatible app found to share this file.")
        }
    }

    SmartIdPrintTheme(darkTheme = isDark) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        uiState = uiState,
                        isDarkTheme = isDark,
                        onToggleTheme = {
                            val next = !isDark
                            uiPrefs.edit().putBoolean("dark_theme", next).apply()
                            viewModel.toggleDarkTheme(isDark)
                        },
                        onSelectPhoto = { launchGallery(ImportTarget.SINGLE_FRESH, allowMultiple = false) },
                        onLaunchCamera = { launchCamera(ImportTarget.SINGLE_FRESH) },
                        onImportFiles = { launchFiles(ImportTarget.SINGLE_FRESH) },
                        onOpenShopMode = {
                            viewModel.enableShopMode()
                            navController.navigate(Routes.SHOP_MODE)
                        },
                        onOpenDocScanner = {
                            navController.navigate(Routes.DOC_IMPORT)
                        },
                        onOpenCalibration = { showCalibrationDialog = true },
                        onOpenPrintSettings = { navController.navigate(Routes.PRINT_SETTINGS) },
                        onContinueActiveSheet = {
                            val dest = if (uiState.isShopMode) Routes.SHOP_MODE else Routes.SETUP
                            navController.navigate(dest)
                        },
                        onApplyPreset = { preset ->
                            viewModel.applyPreset(preset)
                            if (uiState.customers.isNotEmpty()) {
                                navController.navigate(Routes.SETUP)
                            }
                        },
                        onOpenProject = { project ->
                            viewModel.openProject(project)
                            val dest = if (project.isShopMode || project.customers.size > 1) {
                                Routes.SHOP_MODE
                            } else {
                                Routes.SETUP
                            }
                            navController.navigate(dest)
                        },
                        onDuplicateProject = { viewModel.duplicateProject(it) },
                        onDeleteProject = { viewModel.deleteProject(it, deletePhotoFiles = false) },
                        onClearRecentHistory = { viewModel.clearRecentHistory() },
                        docProjects = docUiState.nonRecentProjects,
                        onOpenDocProject = { docProject ->
                            docViewModel.openDocumentProject(docProject)
                            navController.navigate(Routes.DOC_COMBINE)
                        },
                        onRenameDocProject = { id, newName ->
                            docViewModel.renameDocumentProject(id, newName)
                        },
                        onDuplicateDocProject = { docViewModel.duplicateDocumentProject(it) },
                        onDeleteDocProject = { docViewModel.deleteDocumentProject(it.id) }
                    )
                }

                composable(Routes.SETUP) {
                    SetupScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onAddPhoto = { launchGallery(ImportTarget.ADD_MORE, allowMultiple = true) },
                        onReplacePhoto = { launchGallery(ImportTarget.REPLACE_ACTIVE, allowMultiple = false) },
                        onOpenEditor = { customerId ->
                            navController.navigate(Routes.editorRoute(customerId))
                        },
                        onOpenShopMode = {
                            viewModel.enableShopMode()
                            navController.navigate(Routes.SHOP_MODE)
                        },
                        onOpenPreview = { navController.navigate(Routes.PREVIEW) },
                        onOpenExport = { navController.navigate(Routes.EXPORT) }
                    )
                }

                composable(Routes.SHOP_MODE) {
                    ShopModeScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onAddFromGallery = { launchGallery(ImportTarget.SHOP_MODE, allowMultiple = true) },
                        onAddFromCamera = { launchCamera(ImportTarget.SHOP_MODE) },
                        onAddFromFiles = { launchFiles(ImportTarget.SHOP_MODE) },
                        onEditCustomerPhoto = { customerId ->
                            navController.navigate(Routes.editorRoute(customerId))
                        },
                        onOpenSheetSettings = { navController.navigate(Routes.SETUP) },
                        onOpenPreview = { navController.navigate(Routes.PREVIEW) },
                        onOpenExport = { navController.navigate(Routes.EXPORT) }
                    )
                }

                composable(
                    route = Routes.EDITOR,
                    arguments = listOf(navArgument("customerId") { type = NavType.StringType })
                ) { entry ->
                    val cid = entry.arguments?.getString("customerId").orEmpty()
                    PhotoEditorScreen(
                        customerId = cid,
                        uiState = uiState,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PREVIEW) {
                    PreviewScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        onBackToSettings = {
                            if (!navController.popBackStack(Routes.SETUP, inclusive = false)) {
                                navController.navigate(Routes.SETUP)
                            }
                        },
                        onProceedToExport = { navController.navigate(Routes.EXPORT) }
                    )
                }

                composable(Routes.EXPORT) {
                    ExportPrintScreen(
                        uiState = uiState,
                        viewModel = viewModel,
                        printSettings = printSettings,
                        onBack = { navController.popBackStack() },
                        onLaunchShareIntent = { launchShareIntent(it) },
                        onOpenCalibration = { showCalibrationDialog = true },
                        onOpenPrintSettings = { navController.navigate(Routes.PRINT_SETTINGS) }
                    )
                }

                composable(Routes.PRINT_SETTINGS) {
                    PrintSettingsScreen(
                        settings = printSettings,
                        viewModel = printSettingsViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                // Feature 2: Smart Document Scanner & A4 Combiner Flow
                composable(Routes.DOC_IMPORT) {
                    DocImportScreen(
                        uiState = docUiState,
                        viewModel = docViewModel,
                        onBack = { navController.popBackStack() },
                        onCameraClick = { launchDocCamera() },
                        onGalleryClick = { launchDocGallery() },
                        onFilesClick = { launchDocFiles() },
                        onReplacePageClick = { docId -> launchDocGallery(replaceId = docId) },
                        onContinueToScanEnhance = { navController.navigate(Routes.DOC_SCAN_ENHANCE) },
                        onSkipToCombine = { navController.navigate(Routes.DOC_COMBINE) }
                    )
                }

                composable(Routes.DOC_SCAN_ENHANCE) {
                    DocScanEnhanceScreen(
                        uiState = docUiState,
                        viewModel = docViewModel,
                        onBack = { navController.popBackStack() },
                        onProceedToCombine = { navController.navigate(Routes.DOC_COMBINE) }
                    )
                }

                composable(Routes.DOC_COMBINE) {
                    DocCombineEditorScreen(
                        uiState = docUiState,
                        viewModel = docViewModel,
                        onBack = { navController.popBackStack() },
                        onAddMoreDocuments = { launchDocGallery() },
                        onEditDocumentScan = { docId ->
                            docViewModel.selectDocument(docId)
                            navController.navigate(Routes.DOC_SCAN_ENHANCE)
                        },
                        onProceedToPreviewPrint = { navController.navigate(Routes.DOC_PREVIEW_PRINT) }
                    )
                }

                composable(Routes.DOC_PREVIEW_PRINT) {
                    DocPreviewPrintScreen(
                        uiState = docUiState,
                        viewModel = docViewModel,
                        printSettings = printSettings,
                        onBack = { navController.popBackStack() },
                        onLaunchShareIntent = { launchShareIntent(it) },
                        onOpenPrintSettings = { navController.navigate(Routes.PRINT_SETTINGS) }
                    )
                }
            }

            // Global Snackbar Host
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 92.dp, start = 16.dp, end = 16.dp)
            )

            // Busy / Export Progress Overlay (shared by Passport & Document Scanner)
            val isAnyBusy = uiState.isBusy || docUiState.isBusy
            val activeBusyMessage = uiState.busyMessage ?: docUiState.busyMessage
            if (isAnyBusy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = activeBusyMessage ?: "Processing...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            // Calibration Dialog
            if (showCalibrationDialog) {
                CalibrationDialog(
                    activeProfile = uiState.activeCalibration ?: CalibrationProfile(),
                    paperWidthMm = uiState.config.effectivePaperWidthMm,
                    paperHeightMm = uiState.config.effectivePaperHeightMm,
                    onPrintTestSheet = {
                        // A toast as well: the snackbar sits behind this dialog.
                        viewModel.printCalibrationSheet(context.findActivity())?.let { error ->
                            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                        }
                    },
                    onSaveCalibration = { viewModel.saveCalibration(it) },
                    onDismiss = { showCalibrationDialog = false }
                )
            }
        }
    }
}
