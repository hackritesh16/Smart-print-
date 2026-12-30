package com.example.core.print

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DirectPrintUiState(
    val discoveredPrinters: List<PrinterDevice> = emptyList(),
    val savedPrinters: List<PrinterDevice> = emptyList(),
    val selectedPrinter: PrinterDevice? = null,
    val selectedPrinterStatus: PrinterCapabilities? = null,
    val statusCheckError: String? = null,
    val isScanning: Boolean = false,
    val isCheckingStatus: Boolean = false,
    val usbPermissionRevision: Int = 0,
    val jobState: DirectPrintJobState = DirectPrintJobState()
)

/**
 * Shared app-scoped controller for direct in-app printing across Passport Sheets,
 * Combined A4 Documents, and Scale Calibration sheets — zero Android PrintManager dialog.
 */
class DirectPrintController private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = DirectPrintStore(appContext)
    private val discovery = PrinterDiscoveryManager(appContext)
    private val client = DirectPrintClient(appContext)

    private val _uiState = MutableStateFlow(DirectPrintUiState())
    val uiState: StateFlow<DirectPrintUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null

    init {
        val saved = store.loadSavedPrinters()
        val lastId = store.loadSelectedPrinterId()
        val selected = saved.firstOrNull { it.id == lastId } ?: saved.firstOrNull()
        _uiState.value = DirectPrintUiState(
            savedPrinters = saved,
            selectedPrinter = selected
        )

        scope.launch {
            discovery.discoveredPrinters.collect { list ->
                _uiState.update { it.copy(discoveredPrinters = list) }
            }
        }
        scope.launch {
            discovery.isScanning.collect { scanning ->
                _uiState.update { it.copy(isScanning = scanning) }
            }
        }
        scope.launch {
            discovery.usbPermissionRevision.collect { rev ->
                _uiState.update { it.copy(usbPermissionRevision = rev) }
            }
        }

        // Non-blocking initial status check if a printer was previously selected.
        if (selected != null && selected.protocol != PrinterProtocol.USB_OTG) {
            refreshSelectedPrinterStatus()
        }
    }

    fun startDiscovery() = discovery.startDiscovery()

    fun stopDiscovery() = discovery.stopDiscovery()

    fun refreshUsbPrinters() = discovery.refreshUsbPrinters()

    fun hasUsbPermission(printer: PrinterDevice): Boolean = discovery.hasUsbPermission(printer)

    fun requestUsbPermission(printer: PrinterDevice) {
        discovery.requestUsbPermission(printer)
    }

    fun selectPrinter(printer: PrinterDevice) {
        val savedPrinter = printer.copy(isSaved = true)
        val updated = (_uiState.value.savedPrinters.filterNot { it.id == savedPrinter.id } + savedPrinter)
            .sortedByDescending { it.id == savedPrinter.id }
        store.savePrinters(updated)
        store.saveSelectedPrinterId(savedPrinter.id)
        _uiState.update {
            it.copy(
                savedPrinters = updated,
                selectedPrinter = savedPrinter,
                selectedPrinterStatus = null,
                statusCheckError = null
            )
        }
        refreshSelectedPrinterStatus()
    }

    fun addManualPrinter(
        name: String,
        protocol: PrinterProtocol,
        host: String,
        port: Int,
        resourcePath: String
    ): Result<PrinterDevice> {
        val device = IppWireCodec.normalizePrinterEndpoint(name, protocol, host, port, resourcePath)
            ?: return Result.failure(IllegalArgumentException("Enter a valid IPv4 address or hostname."))
        selectPrinter(device)
        return Result.success(device)
    }

    fun removeSavedPrinter(printerId: String) {
        val updated = _uiState.value.savedPrinters.filterNot { it.id == printerId }
        store.savePrinters(updated)
        val nextSelected = if (_uiState.value.selectedPrinter?.id == printerId) {
            updated.firstOrNull()
        } else {
            _uiState.value.selectedPrinter
        }
        store.saveSelectedPrinterId(nextSelected?.id)
        _uiState.update {
            it.copy(
                savedPrinters = updated,
                selectedPrinter = nextSelected,
                selectedPrinterStatus = null,
                statusCheckError = null
            )
        }
    }

    fun refreshSelectedPrinterStatus() {
        val printer = _uiState.value.selectedPrinter ?: return
        scope.launch {
            _uiState.update { it.copy(isCheckingStatus = true, statusCheckError = null) }
            val result = client.queryCapabilities(printer)
            _uiState.update { cur ->
                if (cur.selectedPrinter?.id != printer.id) return@update cur
                if (result.isSuccess) {
                    val caps = result.getOrNull()
                    val improvedName = if (
                        caps?.makeAndModel?.isNotBlank() == true &&
                        (printer.name.startsWith(printer.host) || printer.name.startsWith("USB Printer"))
                    ) {
                        caps.makeAndModel
                    } else {
                        printer.name
                    }
                    cur.copy(
                        isCheckingStatus = false,
                        selectedPrinter = printer.copy(name = improvedName),
                        selectedPrinterStatus = caps,
                        statusCheckError = null
                    )
                } else {
                    cur.copy(
                        isCheckingStatus = false,
                        selectedPrinterStatus = null,
                        statusCheckError = result.exceptionOrNull()?.message ?: "Printer unreachable."
                    )
                }
            }
        }
    }

    fun dismissJobState() {
        if (!_uiState.value.jobState.isActive) {
            _uiState.update { it.copy(jobState = DirectPrintJobState()) }
        }
    }

    fun cancelActiveJob() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update {
            it.copy(
                jobState = it.jobState.copy(
                    phase = PrintJobPhase.CANCELLED,
                    statusMessage = "Print job cancelled.",
                    errorDetails = null
                )
            )
        }
    }

    /**
     * Renders [sourcePdfProvider] on a background thread, transforms it with all [settings],
     * verifies printer reachability/format compatibility, and transmits directly inside Smart Print.
     */
    fun printPdfJob(
        jobName: String,
        settings: DirectPrintJobSettings,
        sourcePdfProvider: suspend (File) -> Unit,
        onCompleted: () -> Unit = {}
    ) {
        val printer = _uiState.value.selectedPrinter
        if (printer == null) {
            _uiState.update {
                it.copy(
                    jobState = DirectPrintJobState(
                        phase = PrintJobPhase.FAILED,
                        jobName = jobName,
                        statusMessage = "No printer selected",
                        errorDetails = "Select a Wi-Fi (IPP), RAW 9100, or USB OTG printer inside Smart Print first."
                    )
                )
            }
            return
        }

        activeJob?.cancel()
        activeJob = scope.launch {
            val cacheDir = appContext.cacheDir
            val rawSourcePdf = File(cacheDir, "dp_src_${System.currentTimeMillis()}.pdf")
            val transformedPdf = File(cacheDir, "dp_ready_${System.currentTimeMillis()}.pdf")
            val tempJpegs = mutableListOf<File>()

            try {
                // 1. Connect & probe printer capabilities
                updateJob(
                    DirectPrintJobState(
                        phase = PrintJobPhase.CONNECTING,
                        jobName = jobName,
                        printerName = printer.name,
                        progress = 0.08f,
                        statusMessage = "Connecting to ${printer.name}..."
                    )
                )
                val capsResult = client.queryCapabilities(printer)
                val caps = capsResult.getOrElse { err ->
                    updateJob(
                        DirectPrintJobState(
                            phase = PrintJobPhase.FAILED,
                            jobName = jobName,
                            printerName = printer.name,
                            statusMessage = "Printer unreachable",
                            errorDetails = err.message ?: "Check Wi-Fi/USB connection and try again."
                        )
                    )
                    return@launch
                }
                _uiState.update { it.copy(selectedPrinterStatus = caps, statusCheckError = null) }

                if (printer.protocol == PrinterProtocol.USB_OTG &&
                    !caps.supportsPdf && !caps.supportsJpeg
                ) {
                    updateJob(
                        DirectPrintJobState(
                            phase = PrintJobPhase.FAILED,
                            jobName = jobName,
                            printerName = printer.name,
                            statusMessage = "Printer driver required",
                            errorDetails = caps.compatibilityNote
                                ?: "This USB printer does not support direct PDF or JPEG streaming."
                        )
                    )
                    return@launch
                }

                if ((printer.protocol == PrinterProtocol.IPP || printer.protocol == PrinterProtocol.IPPS) &&
                    caps.preferredDocumentFormat() == null &&
                    caps.documentFormatsSupported.isNotEmpty()
                ) {
                    updateJob(
                        DirectPrintJobState(
                            phase = PrintJobPhase.FAILED,
                            jobName = jobName,
                            printerName = printer.name,
                            statusMessage = "Unsupported printer format",
                            errorDetails = caps.compatibilityNote
                                ?: "Printer does not support direct application/pdf or image/jpeg."
                        )
                    )
                    return@launch
                }

                // 2. Render source PDF & apply all 7 direct-print settings
                updateJob(
                    DirectPrintJobState(
                        phase = PrintJobPhase.RENDERING,
                        jobName = jobName,
                        printerName = printer.name,
                        progress = 0.25f,
                        statusMessage = "Preparing ${settings.compactSummary()}..."
                    )
                )
                withContext(Dispatchers.IO) {
                    sourcePdfProvider(rawSourcePdf)
                }

                val usePdf = when (printer.protocol) {
                    PrinterProtocol.IPP, PrinterProtocol.IPPS -> caps.supportsPdf || caps.documentFormatsSupported.isEmpty()
                    PrinterProtocol.RAW_9100 -> true
                    PrinterProtocol.USB_OTG -> caps.supportsPdf || !caps.supportsJpeg
                }
                val bakeCopies = when (printer.protocol) {
                    PrinterProtocol.IPP, PrinterProtocol.IPPS -> !usePdf || caps.maxCopies < settings.copies
                    PrinterProtocol.RAW_9100, PrinterProtocol.USB_OTG -> true
                }

                val outPages = withContext(Dispatchers.Default) {
                    DirectPrintDocumentBuilder.buildPrintReadyPdf(
                        sourcePdf = rawSourcePdf,
                        outputPdf = transformedPdf,
                        settings = settings,
                        bakeCopiesIntoDocument = bakeCopies
                    )
                }

                // 3. Transmit directly using the selected protocol
                updateJob(
                    DirectPrintJobState(
                        phase = PrintJobPhase.TRANSMITTING,
                        jobName = jobName,
                        printerName = printer.name,
                        progress = 0.42f,
                        statusMessage = "Sending $outPages page(s) to ${printer.name}..."
                    )
                )

                when (printer.protocol) {
                    PrinterProtocol.IPP, PrinterProtocol.IPPS -> {
                        if (usePdf) {
                            val header = IppWireCodec.encodePrintJobHeader(
                                printerUri = printer.endpointUri(),
                                jobName = jobName,
                                documentFormat = "application/pdf",
                                settings = settings,
                                bakeCopiesIntoDocument = bakeCopies,
                                minimalCompatibilityMode = false
                            )
                            val fallbackHeader = IppWireCodec.encodePrintJobHeader(
                                printerUri = printer.endpointUri(),
                                jobName = jobName,
                                documentFormat = "application/pdf",
                                settings = settings,
                                bakeCopiesIntoDocument = bakeCopies,
                                minimalCompatibilityMode = true
                            )
                            val resp = client.sendIppPrintJob(
                                printer = printer,
                                headerBytes = header,
                                payloadFile = transformedPdf,
                                fallbackHeaderBytes = fallbackHeader
                            ) { pct ->
                                updateJob(
                                    _uiState.value.jobState.copy(
                                        phase = PrintJobPhase.TRANSMITTING,
                                        progress = 0.42f + pct * 0.40f,
                                        statusMessage = "Sending PDF (${(pct * 100).toInt()}%)..."
                                    )
                                )
                            }.getOrThrow()

                            monitorIppJobIfSupported(printer, jobName, resp.jobId, resp.jobStateLabel())
                        } else {
                            // JPEG fallback for budget Wi-Fi printers that lack application/pdf
                            val jpegs = withContext(Dispatchers.Default) {
                                DirectPrintDocumentBuilder.renderPdfToJpegPages(transformedPdf, cacheDir, settings)
                            }
                            tempJpegs.addAll(jpegs)
                            var lastJobId: Int? = null
                            var lastStateLabel = "Submitted"
                            jpegs.forEachIndexed { idx, jpgFile ->
                                val pageJobName = if (jpegs.size == 1) jobName else "${jobName}_p${idx + 1}"
                                val header = IppWireCodec.encodePrintJobHeader(
                                    printerUri = printer.endpointUri(),
                                    jobName = pageJobName,
                                    documentFormat = "image/jpeg",
                                    settings = settings,
                                    bakeCopiesIntoDocument = true,
                                    minimalCompatibilityMode = false
                                )
                                val fallback = IppWireCodec.encodePrintJobHeader(
                                    printerUri = printer.endpointUri(),
                                    jobName = pageJobName,
                                    documentFormat = "image/jpeg",
                                    settings = settings,
                                    bakeCopiesIntoDocument = true,
                                    minimalCompatibilityMode = true
                                )
                                val resp = client.sendIppPrintJob(
                                    printer = printer,
                                    headerBytes = header,
                                    payloadFile = jpgFile,
                                    fallbackHeaderBytes = fallback
                                ) { pct ->
                                    val overall = (idx + pct) / jpegs.size.coerceAtLeast(1)
                                    updateJob(
                                        _uiState.value.jobState.copy(
                                            phase = PrintJobPhase.TRANSMITTING,
                                            progress = 0.42f + overall * 0.42f,
                                            statusMessage = "Sending page ${idx + 1}/${jpegs.size} (${(pct * 100).toInt()}%)..."
                                        )
                                    )
                                }.getOrThrow()
                                lastJobId = resp.jobId
                                lastStateLabel = resp.jobStateLabel()
                            }
                            monitorIppJobIfSupported(printer, jobName, lastJobId, lastStateLabel)
                        }
                    }

                    PrinterProtocol.RAW_9100 -> {
                        client.sendRawTcpPrintJob(printer, transformedPdf) { pct ->
                            updateJob(
                                _uiState.value.jobState.copy(
                                    phase = PrintJobPhase.TRANSMITTING,
                                    progress = 0.42f + pct * 0.54f,
                                    statusMessage = "Sending via RAW 9100 (${(pct * 100).toInt()}%)..."
                                )
                            )
                        }.getOrThrow()
                        updateJob(
                            DirectPrintJobState(
                                phase = PrintJobPhase.COMPLETED,
                                jobName = jobName,
                                printerName = printer.name,
                                progress = 1f,
                                statusMessage = "Sent directly to ${printer.name} ($outPages page(s))."
                            )
                        )
                    }

                    PrinterProtocol.USB_OTG -> {
                        val payload = if (caps.supportsJpeg && !caps.supportsPdf) {
                            val jpegs = withContext(Dispatchers.Default) {
                                DirectPrintDocumentBuilder.renderPdfToJpegPages(transformedPdf, cacheDir, settings)
                            }
                            tempJpegs.addAll(jpegs)
                            jpegs.firstOrNull() ?: transformedPdf
                        } else transformedPdf
                        client.sendUsbPrintJob(printer, payload) { pct ->
                            updateJob(
                                _uiState.value.jobState.copy(
                                    phase = PrintJobPhase.TRANSMITTING,
                                    progress = 0.42f + pct * 0.54f,
                                    statusMessage = "Sending via USB OTG (${(pct * 100).toInt()}%)..."
                                )
                            )
                        }.getOrThrow()
                        updateJob(
                            DirectPrintJobState(
                                phase = PrintJobPhase.COMPLETED,
                                jobName = jobName,
                                printerName = printer.name,
                                progress = 1f,
                                statusMessage = "Sent over USB to ${printer.name} ($outPages page(s))."
                            )
                        )
                    }
                }

                onCompleted()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                updateJob(
                    DirectPrintJobState(
                        phase = PrintJobPhase.FAILED,
                        jobName = jobName,
                        printerName = printer.name,
                        statusMessage = "Printing failed",
                        errorDetails = e.message ?: "Unexpected printer communication error."
                    )
                )
            } finally {
                runCatching { rawSourcePdf.delete() }
                runCatching { transformedPdf.delete() }
                tempJpegs.forEach { runCatching { it.delete() } }
            }
        }
    }

    private suspend fun monitorIppJobIfSupported(
        printer: PrinterDevice,
        jobName: String,
        jobId: Int?,
        initialState: String
    ) {
        if (jobId == null || jobId <= 0) {
            updateJob(
                DirectPrintJobState(
                    phase = PrintJobPhase.COMPLETED,
                    jobName = jobName,
                    printerName = printer.name,
                    progress = 1f,
                    statusMessage = "Print job accepted by ${printer.name}.",
                    ippJobState = initialState
                )
            )
            return
        }

        updateJob(
            DirectPrintJobState(
                phase = PrintJobPhase.MONITORING,
                jobName = jobName,
                printerName = printer.name,
                progress = 0.86f,
                statusMessage = "Printer job #$jobId: $initialState...",
                ippJobId = jobId,
                ippJobState = initialState
            )
        )

        repeat(10) { attempt ->
            delay(2000)
            val poll = client.pollIppJobStatus(printer, jobId).getOrNull() ?: return@repeat
            val code = poll.jobStateCode
            val label = poll.jobStateLabel()
            val impressions = poll.jobImpressionsCompleted?.takeIf { it > 0 }?.let { " • $it page(s) printed" }.orEmpty()
            when (code) {
                9 -> {
                    updateJob(
                        DirectPrintJobState(
                            phase = PrintJobPhase.COMPLETED,
                            jobName = jobName,
                            printerName = printer.name,
                            progress = 1f,
                            statusMessage = "Completed on ${printer.name}$impressions.",
                            ippJobId = jobId,
                            ippJobState = label
                        )
                    )
                    return
                }
                7, 8 -> {
                    val reason = poll.jobStateReasons.firstOrNull()?.replace('-', ' ')
                    updateJob(
                        DirectPrintJobState(
                            phase = PrintJobPhase.FAILED,
                            jobName = jobName,
                            printerName = printer.name,
                            statusMessage = "Printer job #$jobId $label",
                            errorDetails = reason ?: "Check paper, ink, and printer cover.",
                            ippJobId = jobId,
                            ippJobState = label
                        )
                    )
                    return
                }
                else -> {
                    updateJob(
                        DirectPrintJobState(
                            phase = PrintJobPhase.MONITORING,
                            jobName = jobName,
                            printerName = printer.name,
                            progress = (0.86f + attempt * 0.012f).coerceAtMost(0.97f),
                            statusMessage = "Printer job #$jobId: $label$impressions...",
                            ippJobId = jobId,
                            ippJobState = label
                        )
                    )
                }
            }
        }

        // Printer accepted the job and is still spooling/printing beyond poll window.
        updateJob(
            DirectPrintJobState(
                phase = PrintJobPhase.COMPLETED,
                jobName = jobName,
                printerName = printer.name,
                progress = 1f,
                statusMessage = "Sent to ${printer.name} (Job #$jobId is printing).",
                ippJobId = jobId,
                ippJobState = _uiState.value.jobState.ippJobState
            )
        )
    }

    private fun updateJob(state: DirectPrintJobState) {
        _uiState.update { it.copy(jobState = state) }
    }

    companion object {
        @Volatile
        private var INSTANCE: DirectPrintController? = null

        fun getInstance(context: Context): DirectPrintController {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: DirectPrintController(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
