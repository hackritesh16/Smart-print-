package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.core.print.BindingOption
import com.example.core.print.CollationMode
import com.example.core.print.DuplexMode
import com.example.core.print.OutputQuality
import com.example.core.print.PagesPerSheet
import com.example.core.print.PaperType
import com.example.core.print.PrintColorMode
import com.example.core.print.PrintOrientation
import com.example.core.print.PrintPaperSize
import com.example.core.print.PrintSettings
import com.example.core.print.PrintSettingsStore
import kotlinx.coroutines.flow.StateFlow

/**
 * Manages user-customizable [PrintSettings] persisted locally via [PrintSettingsStore].
 */
class PrintSettingsViewModel(application: Application) : AndroidViewModel(application) {

    val store: PrintSettingsStore = PrintSettingsStore.create(application)
    val settings: StateFlow<PrintSettings> = store.settings

    fun setOrientation(orientation: PrintOrientation) =
        store.update { it.copy(orientation = orientation) }

    fun setDuplexMode(duplexMode: DuplexMode) =
        store.update { it.copy(duplexMode = duplexMode) }

    fun setCollation(collation: CollationMode) =
        store.update { it.copy(collation = collation) }

    fun setPagesPerSheet(pagesPerSheet: PagesPerSheet) =
        store.update { it.copy(pagesPerSheet = pagesPerSheet) }

    fun setPaperSize(paperSize: PrintPaperSize) =
        store.update { it.copy(paperSize = paperSize) }

    fun setPaperType(paperType: PaperType) =
        store.update { it.copy(paperType = paperType) }

    fun setOutputQuality(outputQuality: OutputQuality) =
        store.update { it.copy(outputQuality = outputQuality) }

    fun setColorMode(colorMode: PrintColorMode) =
        store.update { it.copy(colorMode = colorMode) }

    fun setBindingOption(bindingOption: BindingOption) =
        store.update { it.copy(bindingOption = bindingOption) }

    fun setCopies(copies: Int) =
        store.update { it.copy(copies = copies.coerceIn(1, 99)) }

    fun setBindingGutterMm(gutterMm: Double) =
        store.update { it.copy(bindingGutterMm = gutterMm.coerceIn(0.0, 30.0)) }

    fun togglePhotoPaperQuickPreset(enable: Boolean) {
        if (enable) {
            store.update { it.applyPhotoPaperQuickPreset() }
        } else {
            store.update {
                it.copy(
                    paperType = PaperType.PLAIN_PAPER,
                    outputQuality = OutputQuality.NORMAL
                )
            }
        }
    }

    fun resetToDefaults() {
        store.reset()
    }
}
