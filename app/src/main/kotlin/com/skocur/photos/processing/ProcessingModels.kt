package com.skocur.photos.processing

import java.nio.file.Path

data class ProcessingSummary(
    val totalJson: Int = 0,
    val merged: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val duplicates: Int = 0,
    val outputRoot: Path,
    val failures: List<FailureDetail> = emptyList()
)

data class ProcessingProgress(
    val total: Int,
    val processed: Int,
    val merged: Int,
    val skipped: Int,
    val failed: Int,
    val currentJson: Path?
) {
    val fraction: Float = if (total == 0) 0f else processed.toFloat() / total.toFloat()

    companion object {
        val Empty = ProcessingProgress(
            total = 0,
            processed = 0,
            merged = 0,
            skipped = 0,
            failed = 0,
            currentJson = null
        )
    }
}

data class JsonEntry(val root: Path, val jsonFile: Path)

fun JsonEntry.normalizedRelativeDir(): Path {
    val parent = jsonFile.parent ?: root
    val relative = root.relativize(parent)
    return NameNormalizer.normalizeRelativePath(relative)
}

data class FailureDetail(
    val jsonFile: Path,
    val reason: String
)
