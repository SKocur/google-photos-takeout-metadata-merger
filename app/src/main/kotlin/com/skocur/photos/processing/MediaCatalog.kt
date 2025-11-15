package com.skocur.photos.processing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

class MediaCatalog private constructor(
    private val filesByName: Map<String, List<MediaRecord>>,
    private val filesByBase: Map<String, List<MediaRecord>>
) {
    fun acquireByName(name: String): MediaRecord? = filesByName[name]?.firstOrNull()

    fun acquireByBase(base: String): MediaRecord? = filesByBase[base]?.firstOrNull()

    companion object {
        suspend fun build(roots: List<Path>, log: suspend (String) -> Unit): MediaCatalog = withContext(Dispatchers.IO) {
            val byName = ConcurrentHashMap<String, MutableList<MediaRecord>>()
            val byBase = ConcurrentHashMap<String, MutableList<MediaRecord>>()
            var scanned = 0

            roots.forEach { root ->
                val normalizedRoot = root.toAbsolutePath().normalize()
                log("Indexing media files under $normalizedRoot")
                Files.walk(normalizedRoot).use { stream ->
                    stream.filter { it.isRegularFile() && !it.name.lowercase(Locale.getDefault()).endsWith(".json") }
                        .forEach { file ->
                            val normalized = file.toAbsolutePath().normalize()
                            val record = MediaRecord(normalizedRoot, normalized)
                            val nameKey = normalized.fileName.toString().lowercase(Locale.getDefault())
                            byName.computeIfAbsent(nameKey) { CopyOnWriteArrayList() }.add(record)

                            val baseKey = nameKey.substringBeforeLast('.', nameKey).lowercase(Locale.getDefault())
                            byBase.computeIfAbsent(baseKey) { CopyOnWriteArrayList() }.add(record)
                            scanned += 1
                        }
                }
            }
            log("Indexed $scanned media files across ${roots.size} root(s)")
            MediaCatalog(
                filesByName = byName.mapValues { it.value.toList() },
                filesByBase = byBase.mapValues { it.value.toList() }
            )
        }
    }
}

data class MediaRecord(
    val root: Path,
    val path: Path
)
