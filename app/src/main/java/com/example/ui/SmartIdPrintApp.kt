package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.model.CalibrationProfile
import com.example.ui.screens.CalibrationDialog
import com.example.ui.screens.ExportPrintScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.PreviewScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.screens.ShopModeScreen
import com.example.ui.theme.SmartIdPrintTheme
import com.example.ui.viewmodel.SmartIdViewModel

object Routes {
    const val HOME = "home"
    const val SETUP = "setup"
    const val PREVIEW = "preview"
    const val EXPORT = "export"
    const val SHOP_MODE = "shop_mode"
    const val EDITOR = "editor/{customerId}"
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
    incomingSharedUris: List<Uri>,
    onIncomingSharedHandled: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = uiState.darkThemeOverride ?: systemDark
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingImportTarget by remember { mutableStateOf(ImportTarget.SINGLE_FRESH) }
    var showCalibrationDialog by remember { mutableStateOf(false) }

    // Show snackbars from ViewModel
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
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
                        onToggleTheme = { viewModel.toggleDarkTheme(isDark) },
                        onSelectPhoto = { launchGallery(ImportTarget.SINGLE_FRESH, allowMultiple = false) },
                        onLaunchCamera = { launchCamera(ImportTarget.SINGLE_FRESH) },
                        onImportFiles = { launchFiles(ImportTarget.SINGLE_FRESH) },
                        onOpenShopMode = {
                            viewModel.enableShopMode()
                            navController.navigate(Routes.SHOP_MODE)
                        },
                        onOpenCalibration = { showCalibrationDialog = true },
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
                        onClearRecentHistory = { viewModel.clearRecentHistory() }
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
                        onBack = { navController.popBackStack() },
                        onLaunchShareIntent = { launchShareIntent(it) },
                        onOpenCalibration = { showCalibrationDialog = true }
                    )
                }
            }

            // Global Snackbar Host
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
            )

            // Busy / Export Progress Overlay
            if (uiState.isBusy) {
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
                                text = uiState.busyMessage ?: "Processing...",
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
                    onPrintTestSheet = { viewModel.printCalibrationSheet() },
                    onSaveCalibration = { viewModel.saveCalibration(it) },
                    onDismiss = { showCalibrationDialog = false }
                )
            }
        }
    }
}
