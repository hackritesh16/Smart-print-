package com.example.core.print

import android.content.Context
import android.content.SharedPreferences
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists the user's last-used [PrintSettings] offline in SharedPreferences as JSON.
 */
class PrintSettingsStore(
    private val prefs: SharedPreferences,
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val adapter = moshi.adapter(PrintSettings::class.java)

    private val _settings = MutableStateFlow(loadInternal())
    val settings: StateFlow<PrintSettings> = _settings.asStateFlow()

    val current: PrintSettings
        get() = _settings.value

    fun save(newSettings: PrintSettings) {
        val sanitized = newSettings.copy(
            copies = newSettings.copies.coerceIn(1, 99),
            bindingGutterMm = newSettings.bindingGutterMm.coerceIn(0.0, 30.0)
        )
        _settings.value = sanitized
        runCatching {
            val json = adapter.toJson(sanitized)
            prefs.edit().putString(KEY_SETTINGS_JSON, json).apply()
        }
    }

    fun update(transform: (PrintSettings) -> PrintSettings): PrintSettings {
        val next = transform(_settings.value)
        save(next)
        return _settings.value
    }

    fun reset(): PrintSettings {
        save(PrintSettings.DEFAULT)
        return PrintSettings.DEFAULT
    }

    private fun loadInternal(): PrintSettings {
        val raw = prefs.getString(KEY_SETTINGS_JSON, null) ?: return PrintSettings.DEFAULT
        return runCatching { adapter.fromJson(raw) }.getOrNull() ?: PrintSettings.DEFAULT
    }

    companion object {
        const val PREFS_NAME = "smart_print_settings_prefs"
        private const val KEY_SETTINGS_JSON = "last_print_settings_json"

        fun create(context: Context): PrintSettingsStore {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return PrintSettingsStore(prefs)
        }
    }
}
