package com.skocur.photos.processing

import com.skocur.photos.model.GooglePhotoMetadata
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import mu.KLogger
import java.nio.file.Path
import kotlin.io.path.readText

@OptIn(ExperimentalSerializationApi::class)
class MetadataParser(
    private val json: Json,
    private val logger: KLogger
) {
    fun parse(jsonFile: Path): MetadataParseResult {
        val rawContent = runCatching { jsonFile.readText() }.getOrElse { ex ->
            val message = "Unable to read file: ${ex.message}"
            logger.warn(ex) { "Unable to read $jsonFile" }
            return MetadataParseResult.Error(message)
        }

        val element = runCatching {
            json.decodeFromString(
                JsonElement.serializer(),
                rawContent
            ) as? JsonObject
        }.getOrElse { ex ->
            val message = "Invalid JSON: ${ex.message}"
            logger.warn(ex) { "Failed to parse JSON structure from $jsonFile" }
            return MetadataParseResult.Error(message)
        } ?: return MetadataParseResult.Error("Unsupported JSON format")

        val normalizedElement = element.normalizeFields()

        val metadata = runCatching {
            json.decodeFromJsonElement(
                GooglePhotoMetadata.serializer(),
                normalizedElement
            )
        }.getOrElse { ex ->
            val message = "Metadata decoding failed: ${ex.message}"
            logger.warn(ex) { "Failed to parse $jsonFile" }
            return MetadataParseResult.Error(message)
        }

        return MetadataParseResult.Success(metadata)
    }

    private fun JsonObject.normalizeFields(): JsonObject {
        val value = this["title"]
        if (value is JsonArray) {
            val titleText = value.firstOrNull()?.jsonPrimitive?.contentOrNull ?: ""
            val mutable = this.toMutableMap()
            mutable["title"] = JsonPrimitive(titleText)
            return JsonObject(mutable)
        }
        return this
    }
}

sealed class MetadataParseResult {
    data class Success(val metadata: GooglePhotoMetadata) : MetadataParseResult()
    data class Error(val reason: String) : MetadataParseResult()
}
