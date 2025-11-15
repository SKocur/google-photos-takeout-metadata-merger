package com.skocur.photos.processing

import com.skocur.photos.model.GeoData
import com.skocur.photos.model.GooglePhotoMetadata
import mu.KLogger
import org.apache.commons.imaging.Imaging
import org.apache.commons.imaging.common.RationalNumber
import org.apache.commons.imaging.formats.jpeg.JpegImageMetadata
import org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter
import org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants
import org.apache.commons.imaging.formats.tiff.constants.GpsTagConstants
import org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants
import org.apache.commons.imaging.formats.tiff.write.TiffOutputSet
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributeView
import java.nio.file.attribute.FileTime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.io.path.extension
import kotlin.math.abs

class MetadataWriter(
    private val userLog: suspend (String) -> Unit,
    private val logger: KLogger
) {
    private val dateFormatter =
        DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss").withZone(ZoneId.systemDefault())
    private val supportedExifExtensions = setOf("jpg", "jpeg", "tif", "tiff")

    suspend fun apply(
        metadata: GooglePhotoMetadata,
        target: Path,
        fallbackInstant: Instant? = null
    ) {
        val effectiveInstant = metadata.primaryInstant() ?: fallbackInstant
        // Initial timestamp set before EXIF manipulation
        effectiveInstant?.let { applyTimestamps(target, it) }

        val extension = target.extension.lowercase(Locale.getDefault())
        val geo = metadata.bestGeo()?.normalized()
        if (extension in supportedExifExtensions && (effectiveInstant != null || geo != null)) {
            try {
                writeExif(target, effectiveInstant, geo)
            } catch (ex: Exception) {
                userLog("EXIF update failed for ${target.fileName}: ${ex.message}")
                logger.warn(ex) { "EXIF update failed for ${target}" }
            }
            effectiveInstant?.let { applyTimestamps(target, it) }
        }
    }

    private fun applyTimestamps(target: Path, instant: Instant) {
        val fileTime = FileTime.from(instant)
        val attributeView = Files.getFileAttributeView(target, BasicFileAttributeView::class.java)
        val appliedWithView = attributeView?.let {
            runCatching { it.setTimes(fileTime, fileTime, fileTime) }.isSuccess
        } ?: false

        if (!appliedWithView) {
            runCatching { Files.setLastModifiedTime(target, fileTime) }
            runCatching { Files.setAttribute(target, "basic:creationTime", fileTime) }
        }
    }

    private fun writeExif(target: Path, instant: Instant?, geo: GeoData?) {
        val file = target.toFile()
        val metadata = Imaging.getMetadata(file) as? JpegImageMetadata
        val outputSet = metadata?.exif?.outputSet ?: TiffOutputSet()

        instant?.let { stamp ->
            val formatted = dateFormatter.format(stamp)
            val exifDirectory = outputSet.getOrCreateExifDirectory()
            exifDirectory.removeField(ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL)
            exifDirectory.removeField(ExifTagConstants.EXIF_TAG_DATE_TIME_DIGITIZED)
            exifDirectory.add(ExifTagConstants.EXIF_TAG_DATE_TIME_ORIGINAL, formatted)
            exifDirectory.add(ExifTagConstants.EXIF_TAG_DATE_TIME_DIGITIZED, formatted)
            val rootDirectory = outputSet.getOrCreateRootDirectory()
            rootDirectory.removeField(TiffTagConstants.TIFF_TAG_DATE_TIME)
            rootDirectory.add(TiffTagConstants.TIFF_TAG_DATE_TIME, formatted)
        }

        geo?.let { data ->
            val gpsDirectory = outputSet.getOrCreateGpsDirectory()
            gpsDirectory.removeField(GpsTagConstants.GPS_TAG_GPS_VERSION_ID)
            gpsDirectory.add(GpsTagConstants.GPS_TAG_GPS_VERSION_ID, *byteArrayOf(2, 0, 0, 0))
            data.latitude?.let { lat ->
                gpsDirectory.removeField(GpsTagConstants.GPS_TAG_GPS_LATITUDE)
                gpsDirectory.removeField(GpsTagConstants.GPS_TAG_GPS_LATITUDE_REF)
                gpsDirectory.add(
                    GpsTagConstants.GPS_TAG_GPS_LATITUDE_REF,
                    if (lat >= 0) {
                        GpsTagConstants.GPS_TAG_GPS_LATITUDE_REF_VALUE_NORTH
                    } else {
                        GpsTagConstants.GPS_TAG_GPS_LATITUDE_REF_VALUE_SOUTH
                    }
                )
                gpsDirectory.add(GpsTagConstants.GPS_TAG_GPS_LATITUDE, *toRational(lat))
            }
            data.longitude?.let { lon ->
                gpsDirectory.removeField(GpsTagConstants.GPS_TAG_GPS_LONGITUDE)
                gpsDirectory.removeField(GpsTagConstants.GPS_TAG_GPS_LONGITUDE_REF)
                gpsDirectory.add(
                    GpsTagConstants.GPS_TAG_GPS_LONGITUDE_REF,
                    if (lon >= 0) {
                        GpsTagConstants.GPS_TAG_GPS_LONGITUDE_REF_VALUE_EAST
                    } else {
                        GpsTagConstants.GPS_TAG_GPS_LONGITUDE_REF_VALUE_WEST
                    }
                )
                gpsDirectory.add(GpsTagConstants.GPS_TAG_GPS_LONGITUDE, *toRational(lon))
            }
            data.altitude?.let { alt ->
                gpsDirectory.removeField(GpsTagConstants.GPS_TAG_GPS_ALTITUDE_REF)
                gpsDirectory.removeField(GpsTagConstants.GPS_TAG_GPS_ALTITUDE)
                val altitudeRef = if (alt >= 0) {
                    GpsTagConstants.GPS_TAG_GPS_ALTITUDE_REF_VALUE_ABOVE_SEA_LEVEL.toByte()
                } else {
                    GpsTagConstants.GPS_TAG_GPS_ALTITUDE_REF_VALUE_BELOW_SEA_LEVEL.toByte()
                }
                gpsDirectory.add(GpsTagConstants.GPS_TAG_GPS_ALTITUDE_REF, altitudeRef)
                gpsDirectory.add(
                    GpsTagConstants.GPS_TAG_GPS_ALTITUDE,
                    RationalNumber.valueOf(abs(alt))
                )
            }
        }

        val tempFile = Files.createTempFile("metadata-", ".jpg")
        Files.newOutputStream(tempFile).use { output ->
            ExifRewriter().updateExifMetadataLossless(file, output, outputSet)
        }
        Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun toRational(value: Double): Array<RationalNumber> {
        val absValue = abs(value)
        val degrees = absValue.toInt()
        val minutesFloat = (absValue - degrees) * 60
        val minutes = minutesFloat.toInt()
        val seconds = (minutesFloat - minutes) * 60
        return arrayOf(
            RationalNumber.valueOf(degrees.toDouble()),
            RationalNumber.valueOf(minutes.toDouble()),
            RationalNumber.valueOf(seconds)
        )
    }
}
