package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import org.springframework.http.HttpStatus
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream
import kotlin.math.roundToInt

private const val MAX_FILE_BYTES = 2L * 1024 * 1024
private const val MAX_IMAGE_PIXELS = 16_000_000L
private const val AVATAR_SIZE = 512

internal fun normalizeProfilePicture(file: MultipartFile): ByteArray {
    if (file.isEmpty) throw invalidImage()
    if (file.size > MAX_FILE_BYTES) {
        throw ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, backendText("backendImageTooLarge"))
    }

    val picture =
        try {
            file.inputStream.use { stream ->
                MemoryCacheImageInputStream(stream).use { input ->
                    val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: throw invalidImage()
                    try {
                        if (reader.formatName.lowercase() !in setOf("png", "jpeg")) {
                            throw ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, backendText("backendImageFormat"))
                        }
                        reader.setInput(input, true, true)
                        val width = reader.getWidth(0)
                        val height = reader.getHeight(0)
                        if (width <= 0 || height <= 0 || width.toLong() * height > MAX_IMAGE_PIXELS) {
                            throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendImageDimensions"))
                        }
                        val subsampling = (maxOf(width, height) / (AVATAR_SIZE * 2)).coerceAtLeast(1)
                        val readParameters =
                            reader.defaultReadParam.apply {
                                setSourceSubsampling(subsampling, subsampling, 0, 0)
                            }
                        reader.read(0, readParameters) ?: throw invalidImage()
                    } finally {
                        reader.dispose()
                    }
                }
            }
        } catch (exception: IOException) {
            throw invalidImage(exception)
        } catch (exception: IllegalArgumentException) {
            throw invalidImage(exception)
        }

    val scale = minOf(1.0, AVATAR_SIZE.toDouble() / maxOf(picture.width, picture.height))
    val width = (picture.width * scale).roundToInt().coerceAtLeast(1)
    val height = (picture.height * scale).roundToInt().coerceAtLeast(1)
    val avatar = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val canvas = avatar.createGraphics()
    try {
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        canvas.drawImage(picture, 0, 0, width, height, null)
    } finally {
        canvas.dispose()
        picture.flush()
    }

    return ByteArrayOutputStream().use { bytes ->
        // Re-encode the pixels so the stored file contains no metadata or original payload.
        check(ImageIO.write(avatar, "png", bytes))
        bytes.toByteArray()
    }
}

private fun invalidImage(cause: Throwable? = null): ResponseStatusException =
    ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidImage"), cause)
