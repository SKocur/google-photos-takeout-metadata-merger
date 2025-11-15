package com.skocur.photos.processing

import java.nio.file.Path

object NameNormalizer {
    private val TAKEOUT_PATTERN = Regex("(?i)takeout(?:\\s+\\d+)?$")

    fun normalizeRootName(name: String?): String {
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isBlank()) return "takeout"
        val withoutHash = stripHashSuffix(trimmed)
        val normalized = if (TAKEOUT_PATTERN.matches(withoutHash)) "Takeout" else withoutHash
        return normalized.ifBlank { "takeout" }
    }

    fun stripHashSuffix(name: String): String {
        val idx = name.lastIndexOf('-')
        if (idx <= 0) return name
        val suffix = name.substring(idx + 1)
        val isHex = suffix.all { it.lowercaseChar() in '0'..'9' || it.lowercaseChar() in 'a'..'f' }
        return if (isHex && suffix.length in 6..12) {
            name.substring(0, idx).trim()
        } else {
            name
        }
    }

    fun isTakeoutFolder(name: String?): Boolean =
        name?.let { TAKEOUT_PATTERN.matches(it.trim()) } ?: false

    fun normalizeRelativePath(relative: Path): Path {
        if (relative.nameCount == 0) return relative
        val first = relative.getName(0).toString()
        return if (isTakeoutFolder(first) && relative.nameCount > 1) {
            relative.subpath(1, relative.nameCount)
        } else {
            relative
        }
    }
}
