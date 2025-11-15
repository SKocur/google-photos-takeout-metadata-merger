package com.skocur.photos.processing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import mu.KotlinLogging
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.stream.Collectors
import kotlin.io.path.absolutePathString
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

private val logger = KotlinLogging.logger {}

class TakeoutProcessor(
    private val outputRoot: Path,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    json: Json = Json { ignoreUnknownKeys = true }
) {
    private val metadataParser = MetadataParser(json, logger)

    suspend fun process(
        directories: List<Path>,
        log: suspend (String) -> Unit,
        onProgress: suspend (ProcessingProgress) -> Unit
    ): ProcessingSummary = withContext(ioDispatcher) {
        val validRoots = directories.map { it.toAbsolutePath().normalize() }
            .filter { it.exists() && Files.isDirectory(it) }

        if (validRoots.isEmpty()) {
            log("No readable directories were provided")
            return@withContext ProcessingSummary(outputRoot = outputRoot)
        }

        Files.createDirectories(outputRoot)

        val entries = validRoots.flatMap { root ->
            val collected = collectJsonEntries(root)
            if (collected.isEmpty()) {
                log("No JSON metadata found under ${root.absolutePathString()}")
            }
            collected
        }

        if (entries.isEmpty()) {
            log("Nothing to process")
            return@withContext ProcessingSummary(outputRoot = outputRoot)
        }

        val catalog = MediaCatalog.build(validRoots, log)
        val mediaLocator = MediaLocator(catalog)
        val metadataWriter = MetadataWriter(log, logger)
        val failureDetails = mutableListOf<FailureDetail>()
        var duplicateCopies = 0
        var merged = 0
        var skipped = 0
        var failed = 0

        onProgress(ProcessingProgress(entries.size, 0, merged, skipped, failed, null))

        entries.forEach { entry ->
            val metadata = when (val parseResult = metadataParser.parse(entry.jsonFile)) {
                is MetadataParseResult.Success -> parseResult.metadata
                is MetadataParseResult.Error -> {
                    failed += 1
                    val reason = parseResult.reason
                    log("Failed to parse metadata from ${entry.jsonFile.name}: $reason")
                    failureDetails += FailureDetail(entry.jsonFile, reason)
                    onProgress(
                        ProcessingProgress(
                            entries.size,
                            merged + skipped + failed,
                            merged,
                            skipped,
                            failed,
                            entry.jsonFile
                        )
                    )
                    return@forEach
                }
            }

            val mediaRecord = mediaLocator.locate(entry.jsonFile, metadata)
            if (mediaRecord == null) {
                skipped += 1
                log("No media file for ${entry.jsonFile.name}")
                onProgress(
                    ProcessingProgress(
                        entries.size,
                        merged + skipped + failed,
                        merged,
                        skipped,
                        failed,
                        entry.jsonFile
                    )
                )
                return@forEach
            }

            try {
                val target = prepareOutputPath(entry, mediaRecord)
                val existed = Files.exists(target)
                Files.createDirectories(target.parent)
                Files.copy(
                    mediaRecord.path,
                    target,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.COPY_ATTRIBUTES
                )
                val fallbackInstant = runCatching {
                    Files.getLastModifiedTime(mediaRecord.path).toInstant()
                }.getOrNull()
                metadataWriter.apply(metadata, target, fallbackInstant)
                merged += 1
                if (existed) {
                    duplicateCopies += 1
                }
            } catch (ex: Exception) {
                failed += 1
                val reason = ex.message ?: "Unknown error"
                log("Failed to merge ${mediaRecord.path.fileName}: $reason")
                failureDetails += FailureDetail(entry.jsonFile, reason)
                logger.warn(ex) { "Failed to process ${mediaRecord.path}" }
            }

            onProgress(
                ProcessingProgress(
                    entries.size,
                    merged + skipped + failed,
                    merged,
                    skipped,
                    failed,
                    entry.jsonFile
                )
            )
        }

        ProcessingSummary(
            totalJson = entries.size,
            merged = merged,
            skipped = skipped,
            failed = failed,
            duplicates = duplicateCopies,
            outputRoot = outputRoot,
            failures = failureDetails.toList()
        )
    }

    private fun collectJsonEntries(root: Path): List<JsonEntry> {
        return try {
            Files.walk(root).use { stream ->
                stream.filter {
                    it.isRegularFile() && it.name.lowercase(Locale.getDefault()).endsWith(".json")
                }
                    .map { JsonEntry(root, it) }
                    .collect(Collectors.toList())
            }
        } catch (ex: IOException) {
            logger.warn(ex) { "Unable to read $root" }
            emptyList()
        }
    }

    private fun prepareOutputPath(entry: JsonEntry, record: MediaRecord): Path {
        val baseFolder = NameNormalizer.normalizeRootName(entry.root.fileName?.toString())
        val relativeDir = entry.normalizedRelativeDir()
        return outputRoot.resolve(baseFolder).resolve(relativeDir).resolve(record.path.fileName)
    }
}
