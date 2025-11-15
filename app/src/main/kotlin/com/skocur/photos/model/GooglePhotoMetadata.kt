package com.skocur.photos.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.Instant

@Serializable
data class GooglePhotoMetadata(
    val title: String? = null,
    val description: String? = null,
    val photoTakenTime: TimestampHolder? = null,
    val creationTime: TimestampHolder? = null,
    val geoData: GeoData? = null,
    val geoDataExif: GeoData? = null
) {
    fun primaryInstant(): Instant? = photoTakenTime?.instant ?: creationTime?.instant

    fun bestGeo(): GeoData? = sequenceOf(geoDataExif, geoData)
        .filterNotNull()
        .firstOrNull { it.hasCoordinates() }
}

@Serializable
data class TimestampHolder(
    @SerialName("timestamp") val timestamp: String? = null
) {
    @Transient
    val instant: Instant? = timestamp?.toLongOrNull()?.let { Instant.ofEpochSecond(it) }
}

@Serializable
data class GeoData(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitude: Double? = null
) {
    fun hasCoordinates(): Boolean = (latitude != null && longitude != null) &&
            (latitude != 0.0 || longitude != 0.0)

    fun normalized(): GeoData? = if (hasCoordinates()) {
        GeoData(latitude = latitude, longitude = longitude, altitude = altitude)
    } else {
        null
    }
}
