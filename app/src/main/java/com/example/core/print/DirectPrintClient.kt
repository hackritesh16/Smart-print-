package com.example.core.print

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import javax.net.ssl.SSLException

/**
 * Performs real direct printer communication without invoking Android's Print Framework dialog:
 * - IPP / IPPS over HTTP/HTTPS (RFC 8010 / 8011) — primary protocol for Brother, HP, Canon, Epson Wi-Fi printers.
 * - RAW TCP (JetDirect port 9100) for PDF-capable network printers.
 * - USB OTG bulk transfer + IEEE 1284 Device ID probing via Android UsbManager.
 */
class DirectPrintClient(private val context: Context) {

    private val usbManager: UsbManager?
        get() = context.getSystemService(Context.USB_SERVICE) as? UsbManager

    suspend fun queryCapabilities(printer: PrinterDevice): Result<PrinterCapabilities> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (printer.protocol) {
                    PrinterProtocol.IPP, PrinterProtocol.IPPS -> queryIppCapabilities(printer)
                    PrinterProtocol.RAW_9100 -> queryRawTcpReachability(printer)
                    PrinterProtocol.USB_OTG -> queryUsbCapabilities(printer)
                }
            }.recoverCatching { throwable ->
                throw IOException(friendlyNetworkError(printer, throwable), throwable)
            }
        }

    private fun queryIppCapabilities(printer: PrinterDevice): PrinterCapabilities {
        val requestBytes = IppWireCodec.encodeGetPrinterAttributes(printer.endpointUri())
        val responseBytes = postIpp(printer.httpUrl(), requestBytes, null) {}
        val ipp = IppWireCodec.parseResponse(responseBytes)
        if (!ipp.isSuccess) {
            throw IOException("Printer responded: ${ipp.statusMessage ?: ipp.statusDescription()}")
        }
        val formats = ipp.documentFormatsSupported
        val supportsPdf = formats.any { it == "application/pdf" }
        val supportsJpeg = formats.any { it == "image/jpeg" || it == "image/jpg" }
        val note = when {
            supportsPdf -> "Direct PDF over IPP supported (exact 100% scale)."
            supportsJpeg -> "Printer accepts JPEG over IPP — pages will render at print DPI automatically."
            formats.isEmpty() -> "Printer did not list supported formats — Smart Print will attempt PDF."
            else -> "Printer reports only: ${formats.take(4).joinToString(", ")}. Direct PDF/JPEG is not advertised."
        }
        return PrinterCapabilities(
            isOnline = ipp.printerStateCode != 5 || !ipp.printerStateReasons.any { it.contains("shutdown") || it.contains("offline") },
            stateLabel = ipp.printerStateLabel(),
            stateReasons = ipp.printerStateReasons,
            makeAndModel = ipp.makeAndModel,
            documentFormatsSupported = formats,
            supportsPdf = supportsPdf || formats.isEmpty(),
            supportsJpeg = supportsJpeg,
            supportsColor = ipp.supportsColor,
            maxCopies = ipp.maxCopies,
            compatibilityNote = note
        )
    }

    private fun queryRawTcpReachability(printer: PrinterDevice): PrinterCapabilities {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(printer.host, printer.port), CONNECT_TIMEOUT_MS)
        }
        return PrinterCapabilities(
            isOnline = true,
            stateLabel = "Online • Port ${printer.port} open",
            supportsPdf = true,
            supportsJpeg = false,
            supportsColor = true,
            maxCopies = 1,
            compatibilityNote = "RAW TCP sends PDF bytes directly. If your printer prints garbled text or stays idle, switch protocol to Wi-Fi / IPP (port 631)."
        )
    }

    private fun queryUsbCapabilities(printer: PrinterDevice): PrinterCapabilities {
        val manager = usbManager ?: throw IOException("USB host service is unavailable on this device.")
        val device = findUsbDevice(manager, printer)
            ?: throw IOException("USB printer is disconnected. Reconnect OTG cable and scan again.")
        if (!manager.hasPermission(device)) {
            throw IOException("USB permission required. Tap Grant Permission next to the printer.")
        }
        val (_, endpoint) = findPrinterInterfaceAndOutEndpoint(device)
            ?: throw IOException("No printer bulk-out endpoint found on this USB device.")
        val deviceIdRaw = readIeee1284DeviceId(manager, device)
        val parsed = deviceIdRaw?.let { IppWireCodec.parseIeee1284DeviceId(it) }.orEmpty()
        val cmds = parsed["CMD"].orEmpty().uppercase()
        val supportsPdf = cmds.contains("PDF")
        val supportsJpeg = cmds.contains("JPEG") || cmds.contains("JPG")
        val model = listOfNotNull(parsed["MFG"], parsed["MDL"]).joinToString(" ").ifBlank { device.productName }
        val note = when {
            supportsPdf -> "USB printer advertises direct PDF ($cmds)."
            supportsJpeg -> "USB printer advertises direct JPEG ($cmds)."
            cmds.isNotEmpty() -> "USB printer advertises CMD: $cmds (no direct PDF/JPEG). Host-based / proprietary USB printers require a manufacturer driver or Wi-Fi IPP."
            else -> "Connected (max packet ${endpoint.maxPacketSize}B). Device did not report IEEE 1284 CMD list — direct PDF/JPEG may require Wi-Fi IPP or vendor driver."
        }
        return PrinterCapabilities(
            isOnline = true,
            stateLabel = "USB Connected",
            makeAndModel = model,
            documentFormatsSupported = cmds.split(',').map { it.trim() }.filter { it.isNotEmpty() },
            supportsPdf = supportsPdf,
            supportsJpeg = supportsJpeg,
            supportsColor = true,
            maxCopies = 1,
            ieee1284DeviceId = deviceIdRaw,
            compatibilityNote = note
        )
    }

    suspend fun sendIppPrintJob(
        printer: PrinterDevice,
        headerBytes: ByteArray,
        payloadFile: File,
        fallbackHeaderBytes: ByteArray? = null,
        onProgress: (Float) -> Unit
    ): Result<IppResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val rawResponse = postIpp(printer.httpUrl(), headerBytes, payloadFile, onProgress)
            val parsed = IppWireCodec.parseResponse(rawResponse)
            if (parsed.isUnsupportedAttributeError && fallbackHeaderBytes != null) {
                val retryRaw = postIpp(printer.httpUrl(), fallbackHeaderBytes, payloadFile, onProgress)
                val retryParsed = IppWireCodec.parseResponse(retryRaw)
                if (!retryParsed.isSuccess) {
                    throw IOException(retryParsed.statusMessage ?: retryParsed.statusDescription())
                }
                return@runCatching retryParsed
            }
            if (!parsed.isSuccess) {
                throw IOException(parsed.statusMessage ?: parsed.statusDescription())
            }
            parsed
        }.recoverCatching { throwable ->
            throw IOException(friendlyNetworkError(printer, throwable), throwable)
        }
    }

    suspend fun pollIppJobStatus(printer: PrinterDevice, jobId: Int): Result<IppResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = IppWireCodec.encodeGetJobAttributes(printer.endpointUri(), jobId)
                val raw = postIpp(printer.httpUrl(), req, null) {}
                IppWireCodec.parseResponse(raw)
            }
        }

    suspend fun sendRawTcpPrintJob(
        printer: PrinterDevice,
        payloadFile: File,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Socket().use { socket ->
                socket.soTimeout = READ_TIMEOUT_MS
                socket.connect(InetSocketAddress(printer.host, printer.port), CONNECT_TIMEOUT_MS)
                val total = payloadFile.length().coerceAtLeast(1L)
                var sent = 0L
                val buf = ByteArray(STREAM_BUFFER_SIZE)
                socket.getOutputStream().use { out ->
                    FileInputStream(payloadFile).use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            sent += read
                            onProgress((sent.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    out.flush()
                }
            }
        }.recoverCatching { throwable ->
            throw IOException(friendlyNetworkError(printer, throwable), throwable)
        }
    }

    suspend fun sendUsbPrintJob(
        printer: PrinterDevice,
        payloadFile: File,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val manager = usbManager ?: throw IOException("USB host service is unavailable.")
            val device = findUsbDevice(manager, printer)
                ?: throw IOException("USB printer disconnected.")
            if (!manager.hasPermission(device)) {
                throw IOException("USB permission denied. Grant permission and retry.")
            }
            val (intf, outEndpoint) = findPrinterInterfaceAndOutEndpoint(device)
                ?: throw IOException("USB device does not expose a printable bulk-out endpoint.")

            val conn = manager.openDevice(device)
                ?: throw IOException("Could not open USB connection to ${printer.name}.")
            try {
                if (!conn.claimInterface(intf, true)) {
                    throw IOException("USB interface busy — close other printing apps and retry.")
                }
                val total = payloadFile.length().coerceAtLeast(1L)
                var sent = 0L
                val chunkSize = outEndpoint.maxPacketSize.coerceIn(512, STREAM_BUFFER_SIZE)
                val buf = ByteArray(chunkSize)
                FileInputStream(payloadFile).use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        val written = conn.bulkTransfer(outEndpoint, buf, read, USB_TRANSFER_TIMEOUT_MS)
                        if (written < 0) {
                            throw IOException("USB transfer interrupted at ${(sent * 100 / total)}%. Check cable and printer status.")
                        }
                        sent += written
                        onProgress((sent.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
                conn.releaseInterface(intf)
                Unit
            } finally {
                conn.close()
            }
        }
    }

    private fun postIpp(
        urlStr: String,
        headerBytes: ByteArray,
        payloadFile: File?,
        onProgress: (Float) -> Unit
    ): ByteArray {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doInput = true
            doOutput = true
            useCaches = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = if (payloadFile != null) WRITE_READ_TIMEOUT_MS else READ_TIMEOUT_MS
            setRequestProperty("Content-Type", "application/ipp")
            setRequestProperty("Accept", "application/ipp")
            setRequestProperty("Connection", "close")
            val totalLen = headerBytes.size.toLong() + (payloadFile?.length() ?: 0L)
            setFixedLengthStreamingMode(totalLen)
        }

        try {
            val total = (headerBytes.size.toLong() + (payloadFile?.length() ?: 0L)).coerceAtLeast(1L)
            var sent = 0L
            conn.outputStream.use { out ->
                out.write(headerBytes)
                sent += headerBytes.size
                if (payloadFile != null) {
                    val buf = ByteArray(STREAM_BUFFER_SIZE)
                    FileInputStream(payloadFile).use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                            sent += read
                            onProgress((sent.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
                out.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { input ->
                val baos = ByteArrayOutputStream()
                input.copyTo(baos)
                baos.toByteArray()
            } ?: ByteArray(0)

            if (code !in 200..299) {
                throw IOException("HTTP $code from printer (check IP, port 631, and path /ipp/print).")
            }
            return body
        } finally {
            conn.disconnect()
        }
    }

    private fun readIeee1284DeviceId(manager: UsbManager, device: UsbDevice): String? {
        val (intf, _) = findPrinterInterfaceAndOutEndpoint(device) ?: return null
        val conn: UsbDeviceConnection = manager.openDevice(device) ?: return null
        return try {
            val buf = ByteArray(1024)
            // IEEE 1284 USB Printer Class GET_DEVICE_ID (bmRequestType=0xA1, bRequest=0x00)
            val len = conn.controlTransfer(0xA1, 0x00, 0, intf.id, buf, buf.size, 2000)
            if (len > 2) {
                val declared = ((buf[0].toInt() and 0xFF) shl 8) or (buf[1].toInt() and 0xFF)
                val end = minOf(len, declared).coerceAtLeast(2)
                String(buf, 2, end - 2, StandardCharsets.US_ASCII)
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn.close()
        }
    }

    private fun findUsbDevice(manager: UsbManager, printer: PrinterDevice): UsbDevice? {
        return manager.deviceList.values.firstOrNull { dev ->
            dev.deviceName == printer.usbDeviceName ||
                (printer.usbVendorId != 0 && dev.vendorId == printer.usbVendorId && dev.productId == printer.usbProductId)
        }
    }

    private fun findPrinterInterfaceAndOutEndpoint(device: UsbDevice): Pair<UsbInterface, UsbEndpoint>? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            if (intf.interfaceClass == UsbConstants.USB_CLASS_PRINTER) {
                for (j in 0 until intf.endpointCount) {
                    val ep = intf.getEndpoint(j)
                    if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                        ep.direction == UsbConstants.USB_DIR_OUT
                    ) {
                        return intf to ep
                    }
                }
            }
        }
        return null
    }

    private fun friendlyNetworkError(printer: PrinterDevice, err: Throwable): String {
        return when (err) {
            is SocketTimeoutException -> "Timed out connecting to ${printer.name} (${printer.host}:${printer.port}). Ensure your phone and printer are on the same Wi-Fi or Wi-Fi Direct network."
            is ConnectException -> "Connection refused by ${printer.host}:${printer.port}. Check that ${printer.protocol.shortLabel} printing is enabled on the printer."
            is UnknownHostException -> "Could not resolve printer address '${printer.host}'. Try entering the printer's IPv4 address (e.g. 192.168.1.50)."
            is SSLException -> "TLS certificate rejected for IPPS (${printer.host}). Switch protocol to Wi-Fi / IPP (port 631) for local printers using self-signed certificates."
            is SecurityException -> "Local network access blocked by device settings. Check app permissions and Wi-Fi connection."
            else -> err.message ?: "Unable to communicate with ${printer.name}."
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 5000
        private const val READ_TIMEOUT_MS = 8000
        private const val WRITE_READ_TIMEOUT_MS = 30000
        private const val USB_TRANSFER_TIMEOUT_MS = 5000
        private const val STREAM_BUFFER_SIZE = 16 * 1024
    }
}
