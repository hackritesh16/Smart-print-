package com.example

import android.app.Activity
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintJobInfo
import android.print.PrintManager
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import com.example.core.export.SheetPrintManager
import com.example.core.layout.PrintLayoutEngine
import com.example.core.model.CalibrationProfile
import com.example.core.model.CustomerPhotoItem
import com.example.core.model.PrintSheetConfig
import com.example.core.scanner.DocumentCombinerEngine
import com.example.core.scanner.DocumentExportAndPrintManager
import com.example.core.scanner.DocumentSheetConfig
import com.example.core.scanner.ScannedDocumentPage
import com.example.ui.findActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.lang.reflect.Proxy

/**
 * Regression tests for "Can print only from an activity". The framework's own
 * PrintManager.print() runs here; only the system print service behind it is faked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrintInitiationTest {

    class PrintHostActivity : Activity() {
        var printService: PrintManager? = null

        override fun getSystemService(name: String): Any? =
            if (name == Context.PRINT_SERVICE) printService else super.getSystemService(name)
    }

    private val application: Application = ApplicationProvider.getApplicationContext()
    private val startedJobs = mutableListOf<String>()
    private var serviceAcceptsJobs = true
    private lateinit var activity: PrintHostActivity

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(PrintHostActivity::class.java).setup().get()
        activity.printService = frameworkPrintManager(activity)
    }

    private fun frameworkPrintManager(context: Context): PrintManager {
        val serviceClass = Class.forName("android.print.IPrintManager")
        val service = Proxy.newProxyInstance(serviceClass.classLoader, arrayOf(serviceClass)) { _, method, args ->
            if (method.name != "print" || !serviceAcceptsJobs) return@newProxyInstance null
            startedJobs += args!![0] as String
            Bundle().apply {
                val info = PrintJobInfo::class.java.getConstructor().newInstance()
                putParcelable(hiddenConstant("EXTRA_PRINT_JOB_INFO"), info)
                val dialog = PendingIntent.getActivity(
                    application, 0, Intent("test.PRINT_DIALOG"), PendingIntent.FLAG_IMMUTABLE
                )
                putParcelable(hiddenConstant("EXTRA_PRINT_DIALOG_INTENT"), dialog.intentSender)
            }
        }
        return PrintManager::class.java
            .getConstructor(Context::class.java, serviceClass, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            .newInstance(context, service, 0, 0)
    }

    private fun hiddenConstant(name: String): String =
        PrintManager::class.java.getDeclaredField(name).apply { isAccessible = true }.get(null) as String

    private fun printPassportSheet(): Result<Unit> {
        val config = PrintSheetConfig()
        val customer = CustomerPhotoItem(
            id = "c1",
            label = "Customer A",
            imagePath = "unused.jpg",
            originalWidthPx = 600,
            originalHeightPx = 800,
            copies = 4
        )
        return SheetPrintManager(application).printSheet(
            activity = activity,
            jobName = "passport_job",
            layout = PrintLayoutEngine.calculateLayout(config, listOf(customer)),
            config = config,
            customersById = mapOf(customer.id to customer),
            calibration = null
        )
    }

    @Test
    fun frameworkRejectsPrintingFromApplicationContext() {
        val manager = frameworkPrintManager(application)
        val adapter: PrintDocumentAdapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) = Unit

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: android.os.ParcelFileDescriptor?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?
            ) = Unit
        }
        val error = assertThrows(IllegalStateException::class.java) {
            manager.print("job", adapter, null)
        }
        assertEquals("Can print only from an activity", error.message)
        assertTrue(startedJobs.isEmpty())
    }

    @Test
    fun passportPhotoPrintStartsFromActivity() {
        printPassportSheet().getOrThrow()
        assertEquals(listOf("passport_job"), startedJobs)
    }

    @Test
    fun documentScannerPrintStartsFromActivity() {
        val config = DocumentSheetConfig()
        val page = ScannedDocumentPage(id = "d1", sourceImagePath = "unused.jpg")
        DocumentExportAndPrintManager(application).printCombinedDocuments(
            activity = activity,
            jobName = "document_job",
            result = DocumentCombinerEngine.arrangeDocuments(config, listOf(page)),
            config = config,
            documentsById = mapOf(page.id to page)
        ).getOrThrow()
        assertEquals(listOf("document_job"), startedJobs)
    }

    @Test
    fun calibrationSheetPrintStartsFromActivity() {
        SheetPrintManager(application)
            .printCalibrationSheet(activity, PrintSheetConfig(), CalibrationProfile())
            .getOrThrow()
        assertEquals(listOf("Smart ID Print — Calibration Sheet"), startedJobs)
    }

    @Test
    fun rejectedJobIsReportedAndLogged() {
        serviceAcceptsJobs = false
        val error = printPassportSheet().exceptionOrNull()
        assertEquals("Android did not create a print job.", error?.message)
        assertTrue(ShadowLog.getLogsForTag("SheetPrintManager").any { it.throwable === error })
    }

    @Test
    fun missingPrintServiceIsReported() {
        activity.printService = null
        val error = printPassportSheet().exceptionOrNull()
        assertEquals("Android Print Service is unavailable on this device.", error?.message)
    }

    @Test
    fun findActivityUnwrapsComposeStyleContexts() {
        assertSame(activity, ContextThemeWrapper(activity, 0).findActivity())
        assertNull(application.findActivity())
    }
}
