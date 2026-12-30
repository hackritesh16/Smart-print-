package com.example.core.print

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Persists saved printers & the last selected printer offline without Room schema changes.
 */
class DirectPrintStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listType = Types.newParameterizedType(List::class.java, PrinterDevice::class.java)
    private val listAdapter = moshi.adapter<List<PrinterDevice>>(listType)

    fun loadSavedPrinters(): List<PrinterDevice> {
        val raw = prefs.getString(KEY_SAVED_PRINTERS, null) ?: return emptyList()
        return runCatching { listAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    fun savePrinters(printers: List<PrinterDevice>) {
        val json = runCatching { listAdapter.toJson(printers) }.getOrNull() ?: return
        prefs.edit().putString(KEY_SAVED_PRINTERS, json).apply()
    }

    fun loadSelectedPrinterId(): String? = prefs.getString(KEY_SELECTED_PRINTER_ID, null)

    fun saveSelectedPrinterId(id: String?) {
        prefs.edit().putString(KEY_SELECTED_PRINTER_ID, id).apply()
    }

    companion object {
        private const val PREFS_NAME = "smart_print_direct_printers"
        private const val KEY_SAVED_PRINTERS = "saved_printers_json"
        private const val KEY_SELECTED_PRINTER_ID = "selected_printer_id"
    }
}
