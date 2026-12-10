package com.example.ui.viewmodel

internal const val NO_ACTIVITY_PRINT_MESSAGE =
    "Printing failed: no active app screen was found. Reopen the app and try again."

internal fun printFailureMessage(error: Throwable?): String {
    val reason = error?.message ?: error?.javaClass?.simpleName ?: "Unknown error"
    return "Printing failed: $reason"
}
