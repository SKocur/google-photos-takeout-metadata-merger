package com.skocur.photos.processing

import com.skocur.photos.model.GooglePhotoMetadata
import java.nio.file.Path
import java.util.Locale
import kotlin.io.path.name

class MediaLocator(
    private val catalog: MediaCatalog
) {
    fun locate(
        jsonFile: Path,
        metadata: GooglePhotoMetadata
    ): MediaRecord? {
        val baseFromName = stripJsonSuffix(jsonFile.name)
        val extensionFromJson = baseFromName.substringAfterLast('.', "")
        val candidateNames = buildCandidateNames(jsonFile, metadata, extensionFromJson)

        candidateNames.forEach { candidate ->
            val found = catalog.acquireByName(candidate)
            if (found != null) {
                return found
            }
        }

        val fallbackNames = buildFallbackBases(jsonFile, metadata)
        fallbackNames.forEach { base ->
            val found = catalog.acquireByBase(base)
            if (found != null) {
                return found
            }
        }

        return null
    }

    private fun buildCandidateNames(
        jsonFile: Path,
        metadata: GooglePhotoMetadata,
        fallbackExtension: String
    ): List<String> {
        val names = linkedSetOf<String>()
        val fromFileName = stripJsonSuffix(jsonFile.name)
        if (fromFileName.isNotBlank()) names += fromFileName

        metadata.title?.takeIf { it.isNotBlank() }?.let { title ->
            names += if (title.contains('.')) title else if (fallbackExtension.isNotEmpty()) "$title.$fallbackExtension" else title
        }

        val variants = mutableListOf<String>()
        names.toList().forEach { variants += generateVariants(it) }
        names += variants
        return names.map { it.lowercase(Locale.getDefault()) }
    }

    private fun generateVariants(baseWithExtension: String): List<String> {
        val dotIndex = baseWithExtension.lastIndexOf('.')
        if (dotIndex <= 0) return emptyList()
        val base = baseWithExtension.substring(0, dotIndex)
        val ext = baseWithExtension.substring(dotIndex + 1)
        val sanitized = sanitize(base)
        val variants = linkedSetOf<String>()
        fun build(name: String) = "${name.trim('.')}.$ext"

        val seeds = listOf(base, sanitized).filter { it.isNotBlank() }
        seeds.forEach { seed ->
            variants += build(seed)
            variants += build("${seed}-edited")
            variants += build("${seed}-editado")
            for (i in 1..3) {
                variants += build("$seed($i)")
            }
            if (seed.length > 47) {
                variants += build(seed.take(47))
            }
        }
        return variants.toList()
    }

    private fun buildFallbackBases(jsonFile: Path, metadata: GooglePhotoMetadata): Set<String> {
        val bases = linkedSetOf<String>()
        val fromFileName = stripJsonSuffix(jsonFile.name)
        bases += fromFileName.substringBeforeLast('.', fromFileName)
        metadata.title?.let { bases += it.substringBeforeLast('.', it) }
        return bases.filter { it.isNotBlank() }
            .map { sanitize(it).lowercase(Locale.getDefault()) }
            .toSet()
    }

    private fun sanitize(input: String): String = input.replace(INVALID_CHARACTERS, "")

    private fun stripJsonSuffix(name: String): String {
        return if (name.lowercase(Locale.getDefault()).endsWith(".json")) {
            name.dropLast(5)
        } else {
            name
        }
    }

    companion object {
        private val INVALID_CHARACTERS = Regex("[\\s%<>?¿=:*#&{}\\[\\]\\\\/@!+|\"'`]+")
    }
}
