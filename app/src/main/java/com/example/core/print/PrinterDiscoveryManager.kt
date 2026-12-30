package com.example.core.print

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.net.Inet4Address
import java.nio.charset.StandardCharsets
import kotlin.coroutines.resume

/**
 * Discovers real printers over:
 * 1) Local Wi-Fi / Wi-Fi Direct mDNS (NsdManager: _ipp._tcp., _ipps._tcp., _pdl-datastream._tcp.)
 * 2) USB OTG (UsbManager: USB_CLASS_PRINTER devices)
 *
 * Compatible with Android 7.0 – Android 16 (iQOO Z11x).
 */
class PrinterDiscoveryManager(private val context: Context) {

    private val nsdManager: NsdManager? = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val usbManager: UsbManager? = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _discovered = MutableStateFlow<List<PrinterDevice>>(emptyList())
    val discoveredPrinters: StateFlow<List<PrinterDevice>> = _discovered.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _usbPermissionRevision = MutableStateFlow(0)
    val usbPermissionRevision: StateFlow<Int> = _usbPermissionRevision.asStateFlow()

    private val activeDiscoveryListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val resolveQueue = Channel<Pair<NsdServiceInfo, PrinterProtocol>>(Channel.UNLIMITED)
    private var resolveWorkerJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var usbReceiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_USB_PERMISSION,
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    _usbPermissionRevision.value += 1
                    mergeUsbPrinters()
                }
            }
        }
    }

    fun startDiscovery() {
        ensureUsbReceiver()
        mergeUsbPrinters()

        if (_isScanning.value) return
        val manager = nsdManager ?: return

        _isScanning.value = true
        acquireMulticastLock()
        startResolveWorker(manager)

        val services = listOf(
            "_ipp._tcp." to PrinterProtocol.IPP,
            "_ipps._tcp." to PrinterProtocol.IPPS,
            "_pdl-datastream._tcp." to PrinterProtocol.RAW_9100
        )

        services.forEach { (serviceType, protocol) ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onStartDiscoveryFailed(type: String?, errorCode: Int) = Unit
                override fun onStopDiscoveryFailed(type: String?, errorCode: Int) = Unit
                override fun onDiscoveryStarted(type: String?) = Unit
                override fun onDiscoveryStopped(type: String?) = Unit

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    resolveQueue.trySend(serviceInfo to protocol)
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    val lostName = serviceInfo.serviceName
                    _discovered.value = _discovered.value.filterNot {
                        it.protocol == protocol && it.name.equals(lostName, ignoreCase = true)
                    }
                }
            }
            runCatching {
                manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                activeDiscoveryListeners.add(listener)
            }
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager
        if (manager != null) {
            activeDiscoveryListeners.forEach { listener ->
                runCatching { manager.stopServiceDiscovery(listener) }
            }
        }
        activeDiscoveryListeners.clear()
        resolveWorkerJob?.cancel()
        resolveWorkerJob = null
        releaseMulticastLock()
        _isScanning.value = false
    }

    fun refreshUsbPrinters() {
        ensureUsbReceiver()
        mergeUsbPrinters()
    }

    fun hasUsbPermission(printer: PrinterDevice): Boolean {
        val manager = usbManager ?: return false
        val device = findUsbDevice(manager, printer) ?: return false
        return manager.hasPermission(device)
    }

    fun requestUsbPermission(printer: PrinterDevice) {
        val manager = usbManager ?: return
        val device = findUsbDevice(manager, printer) ?: return
        ensureUsbReceiver()
        val intent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, device.deviceId, intent, flags)
        manager.requestPermission(device, pendingIntent)
    }

    private fun startResolveWorker(manager: NsdManager) {
        resolveWorkerJob?.cancel()
        resolveWorkerJob = scope.launch {
            for ((serviceInfo, protocol) in resolveQueue) {
                val resolved = resolveSingleService(manager, serviceInfo) ?: continue
                val printer = toPrinterDevice(resolved, protocol) ?: continue
                upsertDiscovered(printer)
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveSingleService(
        manager: NsdManager,
        serviceInfo: NsdServiceInfo
    ): NsdServiceInfo? = suspendCancellableCoroutine { cont ->
        runCatching {
            manager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) {
                    if (cont.isActive) cont.resume(null)
                }

                override fun onServiceResolved(info: NsdServiceInfo?) {
                    if (cont.isActive) cont.resume(info)
                }
            })
        }.onFailure {
            if (cont.isActive) cont.resume(null)
        }
    }

    @Suppress("DEPRECATION")
    private fun toPrinterDevice(info: NsdServiceInfo, protocol: PrinterProtocol): PrinterDevice? {
        val hostAddr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val addrs = info.hostAddresses
            addrs.firstOrNull { it is Inet4Address }?.hostAddress
                ?: addrs.firstOrNull()?.hostAddress
        } else {
            info.host?.hostAddress
        } ?: return null

        val cleanedHost = hostAddr.substringBefore('%').trim()
        if (cleanedHost.isEmpty()) return null
        val port = if (info.port in 1..65535) info.port else protocol.defaultPort

        val txt = info.attributes.orEmpty()
        val rpRaw = txt["rp"]?.let { String(it, StandardCharsets.UTF_8) }?.trim().orEmpty()
        val resourcePath = if (protocol == PrinterProtocol.IPP || protocol == PrinterProtocol.IPPS) {
            when {
                rpRaw.isEmpty() -> protocol.defaultPath
                rpRaw.startsWith("/") -> rpRaw
                else -> "/$rpRaw"
            }
        } else ""

        val friendlyName = txt["ty"]?.let { String(it, StandardCharsets.UTF_8) }?.trim()?.takeIf { it.isNotEmpty() }
            ?: info.serviceName.trim()

        val scheme = when (protocol) {
            PrinterProtocol.IPP -> "ipp"
            PrinterProtocol.IPPS -> "ipps"
            PrinterProtocol.RAW_9100 -> "raw"
            PrinterProtocol.USB_OTG -> "usb"
        }
        return PrinterDevice(
            id = "$scheme://$cleanedHost:$port$resourcePath",
            name = friendlyName,
            protocol = protocol,
            host = cleanedHost,
            port = port,
            resourcePath = resourcePath,
            isSaved = false
        )
    }

    private fun mergeUsbPrinters() {
        val manager = usbManager ?: return
        val usbList = manager.deviceList.values.filter { isPrinterClassDevice(it) }.map { dev ->
            val displayName = dev.productName?.takeIf { it.isNotBlank() }
                ?: dev.manufacturerName?.takeIf { it.isNotBlank() }?.let { "$it USB Printer" }
                ?: "USB Printer (${dev.vendorId}:${dev.productId})"
            PrinterDevice(
                id = "usb:${dev.vendorId}:${dev.productId}:${dev.deviceName}",
                name = displayName,
                protocol = PrinterProtocol.USB_OTG,
                usbDeviceName = dev.deviceName,
                usbVendorId = dev.vendorId,
                usbProductId = dev.productId,
                isSaved = false
            )
        }
        val networkOnly = _discovered.value.filter { it.protocol != PrinterProtocol.USB_OTG }
        _discovered.value = networkOnly + usbList
    }

    private fun upsertDiscovered(printer: PrinterDevice) {
        val current = _discovered.value.toMutableList()
        val idx = current.indexOfFirst { it.id == printer.id }
        if (idx >= 0) current[idx] = printer else current.add(0, printer)
        _discovered.value = current
    }

    private fun isPrinterClassDevice(device: UsbDevice): Boolean {
        for (i in 0 until device.interfaceCount) {
            if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_PRINTER) return true
        }
        return false
    }

    private fun findUsbDevice(manager: UsbManager, printer: PrinterDevice): UsbDevice? {
        return manager.deviceList.values.firstOrNull { dev ->
            dev.deviceName == printer.usbDeviceName ||
                (printer.usbVendorId != 0 && dev.vendorId == printer.usbVendorId && dev.productId == printer.usbProductId)
        }
    }

    private fun ensureUsbReceiver() {
        if (usbReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        runCatching {
            ContextCompat.registerReceiver(context, usbReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            usbReceiverRegistered = true
        }
    }

    private fun acquireMulticastLock() {
        if (multicastLock?.isHeld == true) return
        runCatching {
            multicastLock = wifiManager?.createMulticastLock("smart_print_mdns")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
    }

    companion object {
        const val ACTION_USB_PERMISSION = "com.example.smartprint.USB_PRINTER_PERMISSION"
    }
}
