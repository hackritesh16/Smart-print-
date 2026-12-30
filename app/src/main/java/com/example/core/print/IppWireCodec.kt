package com.example.core.print

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.charset.StandardCharsets
import kotlin.math.abs

data class IppResponse(
    val versionMajor: Int,
    val versionMinor: Int,
    val statusCode: Int,
    val requestId: Int,
    val attributes: Map<String, List<Any>>
) {
    val isSuccess: Boolean get() = statusCode in 0x0000..0x0002

    val isUnsupportedAttributeError: Boolean
        get() = statusCode == 0x040B || statusCode == 0x040A || statusCode == 0x0406

    val statusMessage: String?
        get() = firstString("status-message")

    val makeAndModel: String?
        get() = firstString("printer-make-and-model")

    val printerStateCode: Int?
        get() = firstInt("printer-state")

    val printerStateReasons: List<String>
        get() = stringList("printer-state-reasons").filter { it != "none" }

    val documentFormatsSupported: List<String>
        get() = stringList("document-format-supported").map { it.lowercase() }

    val supportsColor: Boolean
        get() = firstBoolean("color-supported") ?: true

    val maxCopies: Int
        get() = firstInt("copies-supported")?.coerceAtLeast(1) ?: 1

    val jobId: Int?
        get() = firstInt("job-id")

    val jobStateCode: Int?
        get() = firstInt("job-state")

    val jobStateReasons: List<String>
        get() = stringList("job-state-reasons").filter { it != "none" }

    val jobImpressionsCompleted: Int?
        get() = firstInt("job-impressions-completed")

    fun printerStateLabel(): String {
        val base = when (printerStateCode) {
            3 -> "Idle • Ready"
            4 -> "Printing"
            5 -> "Stopped"
            else -> if (isSuccess) "Online" else "Unavailable"
        }
        val notable = printerStateReasons.firstOrNull { reason ->
            !reason.endsWith("-report") && reason != "none"
        }?.replace('-', ' ')?.replaceFirstChar { it.uppercase() }
        return if (notable != null && printerStateCode == 5) "$base • $notable" else base
    }

    fun jobStateLabel(): String = when (jobStateCode) {
        3 -> "Pending"
        4 -> "Held"
        5 -> "Processing"
        6 -> "Stopped"
        7 -> "Canceled"
        8 -> "Aborted"
        9 -> "Completed"
        else -> "Submitted"
    }

    fun statusDescription(): String = when (statusCode) {
        0x0000 -> "OK"
        0x0001 -> "OK (some optional attributes ignored)"
        0x0002 -> "OK (conflicting attributes resolved)"
        0x0400 -> "Bad IPP request (0x0400)"
        0x0401 -> "Printer requires authentication (0x0401)"
        0x0403 -> "Not authorized to print on this printer (0x0403)"
        0x0406 -> "Requested printer URI not found (0x0406)"
        0x040A -> "Document format not supported by printer (0x040A)"
        0x040B -> "One or more print attributes not supported (0x040B)"
        0x0500 -> "Internal printer error (0x0500)"
        0x0503 -> "Printer service unavailable (0x0503)"
        0x0507 -> "Printer is busy — try again shortly (0x0507)"
        else -> "IPP status 0x${statusCode.toString(16).uppercase()}"
    }

    fun firstString(name: String): String? =
        attributes[name]?.firstOrNull { it is String } as? String

    fun stringList(name: String): List<String> =
        attributes[name]?.filterIsInstance<String>().orEmpty()

    fun firstInt(name: String): Int? =
        attributes[name]?.firstOrNull { it is Int } as? Int

    fun firstBoolean(name: String): Boolean? =
        attributes[name]?.firstOrNull { it is Boolean } as? Boolean
}

/**
 * Pure Kotlin RFC 8010 / RFC 8011 binary IPP 1.1 / 2.0 wire encoder & decoder.
 */
object IppWireCodec {
    const val OP_PRINT_JOB = 0x0002
    const val OP_GET_JOB_ATTRIBUTES = 0x0009
    const val OP_GET_PRINTER_ATTRIBUTES = 0x000B

    private const val TAG_OPERATION_ATTRS = 0x01
    private const val TAG_JOB_ATTRS = 0x02
    private const val TAG_END_OF_ATTRS = 0x03

    private const val TAG_INTEGER = 0x21
    private const val TAG_BOOLEAN = 0x22
    private const val TAG_ENUM = 0x23
    private const val TAG_OCTET_STRING = 0x30
    private const val TAG_DATE_TIME = 0x31
    private const val TAG_RESOLUTION = 0x32
    private const val TAG_RANGE_OF_INT = 0x33
    private const val TAG_TEXT_WITH_LANG = 0x35
    private const val TAG_NAME_WITH_LANG = 0x36
    private const val TAG_TEXT_WITHOUT_LANG = 0x41
    private const val TAG_NAME_WITHOUT_LANG = 0x42
    private const val TAG_KEYWORD = 0x44
    private const val TAG_URI = 0x45
    private const val TAG_URI_SCHEME = 0x46
    private const val TAG_CHARSET = 0x47
    private const val TAG_NATURAL_LANGUAGE = 0x48
    private const val TAG_MIME_MEDIA_TYPE = 0x49

    fun encodeGetPrinterAttributes(
        printerUri: String,
        requestId: Int = 1,
        majorVersion: Int = 1,
        minorVersion: Int = 1
    ): ByteArray {
        val baos = ByteArrayOutputStream(256)
        val out = DataOutputStream(baos)
        writeHeader(out, majorVersion, minorVersion, OP_GET_PRINTER_ATTRIBUTES, requestId)
        out.writeByte(TAG_OPERATION_ATTRS)
        writeStringAttr(out, TAG_CHARSET, "attributes-charset", "utf-8")
        writeStringAttr(out, TAG_NATURAL_LANGUAGE, "attributes-natural-language", "en-us")
        writeStringAttr(out, TAG_URI, "printer-uri", printerUri)
        val requested = listOf(
            "printer-name",
            "printer-make-and-model",
            "printer-state",
            "printer-state-reasons",
            "document-format-supported",
            "color-supported",
            "copies-supported",
            "media-supported"
        )
        requested.forEachIndexed { idx, kw ->
            writeStringAttr(out, TAG_KEYWORD, if (idx == 0) "requested-attributes" else "", kw)
        }
        out.writeByte(TAG_END_OF_ATTRS)
        out.flush()
        return baos.toByteArray()
    }

    fun encodeGetJobAttributes(
        printerUri: String,
        jobId: Int,
        requestId: Int = 2,
        majorVersion: Int = 1,
        minorVersion: Int = 1
    ): ByteArray {
        val baos = ByteArrayOutputStream(192)
        val out = DataOutputStream(baos)
        writeHeader(out, majorVersion, minorVersion, OP_GET_JOB_ATTRIBUTES, requestId)
        out.writeByte(TAG_OPERATION_ATTRS)
        writeStringAttr(out, TAG_CHARSET, "attributes-charset", "utf-8")
        writeStringAttr(out, TAG_NATURAL_LANGUAGE, "attributes-natural-language", "en-us")
        writeStringAttr(out, TAG_URI, "printer-uri", printerUri)
        writeIntAttr(out, TAG_INTEGER, "job-id", jobId)
        writeStringAttr(out, TAG_NAME_WITHOUT_LANG, "requesting-user-name", "SmartPrint")
        out.writeByte(TAG_END_OF_ATTRS)
        out.flush()
        return baos.toByteArray()
    }

    fun encodePrintJobHeader(
        printerUri: String,
        jobName: String,
        documentFormat: String,
        settings: DirectPrintJobSettings,
        bakeCopiesIntoDocument: Boolean,
        minimalCompatibilityMode: Boolean = false,
        requestId: Int = 3
    ): ByteArray {
        val baos = ByteArrayOutputStream(384)
        val out = DataOutputStream(baos)
        writeHeader(out, 1, 1, OP_PRINT_JOB, requestId)

        out.writeByte(TAG_OPERATION_ATTRS)
        writeStringAttr(out, TAG_CHARSET, "attributes-charset", "utf-8")
        writeStringAttr(out, TAG_NATURAL_LANGUAGE, "attributes-natural-language", "en-us")
        writeStringAttr(out, TAG_URI, "printer-uri", printerUri)
        writeStringAttr(out, TAG_NAME_WITHOUT_LANG, "requesting-user-name", "SmartPrint")
        writeStringAttr(out, TAG_NAME_WITHOUT_LANG, "job-name", jobName.take(120).ifBlank { "SmartPrint Job" })
        writeStringAttr(out, TAG_MIME_MEDIA_TYPE, "document-format", documentFormat)

        val needsJobAttrs = (!bakeCopiesIntoDocument && settings.copies > 1) || !minimalCompatibilityMode
        if (needsJobAttrs) {
            out.writeByte(TAG_JOB_ATTRS)
            if (!bakeCopiesIntoDocument && settings.copies > 1) {
                writeIntAttr(out, TAG_INTEGER, "copies", settings.copies.coerceIn(1, 99))
            }
            if (!minimalCompatibilityMode) {
                val orientEnum = if (settings.orientation == com.example.core.model.PageOrientation.LANDSCAPE) 4 else 3
                writeIntAttr(out, TAG_ENUM, "orientation-requested", orientEnum)
                writeStringAttr(out, TAG_KEYWORD, "print-color-mode", settings.colorMode.ippValue)
                writeIntAttr(out, TAG_ENUM, "print-quality", settings.quality.ippQuality)
                writeStringAttr(out, TAG_KEYWORD, "media", resolveIppMediaKeyword(settings.paperWidthMm, settings.paperHeightMm))
                writeStringAttr(out, TAG_KEYWORD, "print-scaling", settings.scaling.ippScaling)
            }
        }

        out.writeByte(TAG_END_OF_ATTRS)
        out.flush()
        return baos.toByteArray()
    }

    fun parseResponse(bytes: ByteArray): IppResponse {
        require(bytes.size >= 8) { "Invalid IPP response (${bytes.size} bytes — expected at least 8)." }
        val input = DataInputStream(ByteArrayInputStream(bytes))
        val major = input.readUnsignedByte()
        val minor = input.readUnsignedByte()
        val statusCode = input.readUnsignedShort()
        val requestId = input.readInt()

        val attrs = linkedMapOf<String, MutableList<Any>>()
        var lastAttrName = ""

        while (input.available() > 0) {
            val tag = input.readUnsignedByte()
            if (tag == TAG_END_OF_ATTRS) break
            // Group delimiter tags (0x01..0x0F)
            if (tag in 0x00..0x0F) {
                lastAttrName = ""
                continue
            }

            if (input.available() < 2) break
            val nameLen = input.readUnsignedShort()
            val name = if (nameLen > 0) {
                val buf = ByteArray(nameLen)
                input.readFully(buf)
                String(buf, StandardCharsets.UTF_8).also { lastAttrName = it }
            } else {
                lastAttrName
            }

            if (input.available() < 2) break
            val valueLen = input.readUnsignedShort()
            if (valueLen > input.available()) break
            val valueBytes = ByteArray(valueLen)
            if (valueLen > 0) input.readFully(valueBytes)

            val parsedValue: Any? = when (tag) {
                TAG_INTEGER, TAG_ENUM -> if (valueLen == 4) {
                    DataInputStream(ByteArrayInputStream(valueBytes)).readInt()
                } else null

                TAG_RANGE_OF_INT -> if (valueLen == 8) {
                    // Return upper bound (e.g. copies-supported = 1..99 -> 99)
                    val dis = DataInputStream(ByteArrayInputStream(valueBytes))
                    dis.readInt() // lower
                    dis.readInt() // upper
                } else null

                TAG_BOOLEAN -> if (valueLen == 1) valueBytes[0].toInt() != 0 else null

                TAG_TEXT_WITHOUT_LANG, TAG_NAME_WITHOUT_LANG, TAG_KEYWORD,
                TAG_URI, TAG_URI_SCHEME, TAG_CHARSET, TAG_NATURAL_LANGUAGE,
                TAG_MIME_MEDIA_TYPE -> String(valueBytes, StandardCharsets.UTF_8)

                TAG_TEXT_WITH_LANG, TAG_NAME_WITH_LANG -> {
                    if (valueLen >= 4) {
                        val dis = DataInputStream(ByteArrayInputStream(valueBytes))
                        val langLen = dis.readUnsignedShort()
                        if (langLen + 4 <= valueLen) {
                            dis.skipBytes(langLen)
                            val txtLen = dis.readUnsignedShort()
                            if (txtLen <= dis.available()) {
                                val tb = ByteArray(txtLen)
                                dis.readFully(tb)
                                String(tb, StandardCharsets.UTF_8)
                            } else null
                        } else null
                    } else null
                }

                TAG_OCTET_STRING, TAG_DATE_TIME, TAG_RESOLUTION -> valueBytes
                else -> null
            }

            if (name.isNotEmpty() && parsedValue != null) {
                attrs.getOrPut(name) { mutableListOf() }.add(parsedValue)
            }
        }

        return IppResponse(
            versionMajor = major,
            versionMinor = minor,
            statusCode = statusCode,
            requestId = requestId,
            attributes = attrs
        )
    }

    fun resolveIppMediaKeyword(widthMm: Double, heightMm: Double): String {
        val shortSide = minOf(widthMm, heightMm)
        val longSide = maxOf(widthMm, heightMm)
        fun near(a: Double, b: Double, tol: Double = 2.0) = abs(a - b) <= tol

        return when {
            near(shortSide, 210.0) && near(longSide, 297.0) -> "iso_a4_210x297mm"
            near(shortSide, 148.0) && near(longSide, 210.0) -> "iso_a5_148x210mm"
            near(shortSide, 215.9) && near(longSide, 279.4) -> "na_letter_8.5x11in"
            near(shortSide, 215.9) && near(longSide, 355.6) -> "na_legal_8.5x14in"
            near(shortSide, 101.6) && near(longSide, 152.4) -> "na_index-4x6_4x6in"
            near(shortSide, 127.0) && near(longSide, 177.8) -> "na_5x7_5x7in"
            near(shortSide, 88.9) && near(longSide, 127.0) -> "oe_photo-l_3.5x5in"
            near(shortSide, 203.2) && near(longSide, 254.0) -> "na_govt-letter_8x10in"
            else -> "custom_min_${shortSide.toInt()}x${longSide.toInt()}mm"
        }
    }

    /**
     * Parses IEEE 1284 Device ID string returned by USB OTG printers (e.g. "MFG:Brother;MDL:DCP-T730DW;CMD:PDF,JPEG;").
     */
    fun parseIeee1284DeviceId(raw: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        raw.trim('\u0000', ' ', '\r', '\n')
            .split(';')
            .forEach { token ->
                val idx = token.indexOf(':')
                if (idx > 0 && idx < token.length - 1) {
                    val key = token.substring(0, idx).trim().uppercase()
                    val value = token.substring(idx + 1).trim()
                    if (key.isNotEmpty()) map[key] = value
                }
            }
        return map
    }

    /**
     * Validates and builds a manual network printer entry.
     */
    fun normalizePrinterEndpoint(
        name: String,
        protocol: PrinterProtocol,
        rawHost: String,
        port: Int,
        resourcePath: String
    ): PrinterDevice? {
        val cleanedHost = rawHost.trim()
            .removePrefix("ipp://")
            .removePrefix("ipps://")
            .removePrefix("http://")
            .removePrefix("https://")
            .removePrefix("socket://")
            .substringBefore('/')
            .substringBefore(':')
            .trim()
        if (cleanedHost.isEmpty() || cleanedHost.contains(' ')) return null

        val safePort = if (port in 1..65535) port else protocol.defaultPort
        val safePath = if (protocol == PrinterProtocol.IPP || protocol == PrinterProtocol.IPPS) {
            val trimmed = resourcePath.trim()
            if (trimmed.isEmpty()) protocol.defaultPath
            else if (trimmed.startsWith("/")) trimmed else "/$trimmed"
        } else ""

        val scheme = when (protocol) {
            PrinterProtocol.IPP -> "ipp"
            PrinterProtocol.IPPS -> "ipps"
            PrinterProtocol.RAW_9100 -> "raw"
            PrinterProtocol.USB_OTG -> "usb"
        }
        val displayName = name.trim().ifEmpty { "$cleanedHost (${protocol.shortLabel})" }
        return PrinterDevice(
            id = "$scheme://$cleanedHost:$safePort$safePath",
            name = displayName,
            protocol = protocol,
            host = cleanedHost,
            port = safePort,
            resourcePath = safePath,
            isSaved = true
        )
    }

    private fun writeHeader(out: DataOutputStream, major: Int, minor: Int, opCode: Int, requestId: Int) {
        out.writeByte(major)
        out.writeByte(minor)
        out.writeShort(opCode)
        out.writeInt(requestId)
    }

    private fun writeStringAttr(out: DataOutputStream, tag: Int, name: String, value: String) {
        val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
        val valueBytes = value.toByteArray(StandardCharsets.UTF_8)
        out.writeByte(tag)
        out.writeShort(nameBytes.size)
        if (nameBytes.isNotEmpty()) out.write(nameBytes)
        out.writeShort(valueBytes.size)
        if (valueBytes.isNotEmpty()) out.write(valueBytes)
    }

    private fun writeIntAttr(out: DataOutputStream, tag: Int, name: String, value: Int) {
        val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
        out.writeByte(tag)
        out.writeShort(nameBytes.size)
        if (nameBytes.isNotEmpty()) out.write(nameBytes)
        out.writeShort(4)
        out.writeInt(value)
    }
}
