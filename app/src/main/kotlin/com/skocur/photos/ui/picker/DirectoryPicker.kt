package com.skocur.photos.ui.picker

import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.nio.file.Path
import java.util.Locale

fun pickDirectory(): Path? = runCatching {
    val dialog = FileDialog(null as Frame?, "Select Google Takeout folder", FileDialog.LOAD).apply {
        isMultipleMode = false
    }

    val propertyKey = "apple.awt.fileDialogForDirectories"
    val previousMacPref = if (isMacOs()) System.getProperty(propertyKey) else null
    if (isMacOs()) {
        System.setProperty(propertyKey, "true")
    }

    try {
        dialog.isVisible = true
        val chosen = dialog.files.firstOrNull { it.isDirectory }
            ?: dialog.file?.takeIf { it.isNotBlank() }?.let { fileName ->
                File(dialog.directory ?: "", fileName)
            }?.takeIf { it.isDirectory }
        chosen?.toPath()
    } finally {
        dialog.dispose()
        if (isMacOs()) {
            if (previousMacPref == null) {
                System.clearProperty(propertyKey)
            } else {
                System.setProperty(propertyKey, previousMacPref)
            }
        }
    }
}.getOrNull()

private fun isMacOs(): Boolean =
    System.getProperty("os.name").lowercase(Locale.getDefault()).contains("mac")
