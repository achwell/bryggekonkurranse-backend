package no.bryggerkonkurranse.service

import jakarta.validation.Validator
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.service.styleimport.StyleImport
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import org.xml.sax.SAXException
import java.io.IOException
import java.time.DateTimeException
import java.util.UUID

data class InspectedStyleImport(
    val format: String,
    val sourceEdition: String,
    val version: StyleVersionWrite,
) {
    val positionalCodes: Boolean get() = format == "Brewers Association PDF"
}

@Service
class StyleGuidelineImportInspector(
    private val guidelines: StyleGuidelineService,
    private val validator: Validator,
) {
    fun inspect(
        guidelineId: UUID,
        file: MultipartFile,
        label: String?,
        edition: String?,
        defaultBjcpEdition: String? = null,
    ): InspectedStyleImport {
        if (file.size > MAX_IMPORT_FILE_BYTES) throw ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE)
        val sourceEdition = edition?.trim()?.ifEmpty { null }
        if (sourceEdition != null && !EDITION_PATTERN.matches(sourceEdition)) throw unrecognizedGuidelines()
        val beverageType = guidelines.getGuideline(guidelineId).beverageType
        val (format, parsedVersion) =
            try {
                StyleImport.read(
                    file = file.bytes,
                    beverage = beverageType,
                    edition = sourceEdition,
                    defaultBjcpEdition = defaultBjcpEdition,
                )
            } catch (_: IOException) {
                throw unrecognizedGuidelines()
            } catch (_: SAXException) {
                throw unrecognizedGuidelines()
            } catch (_: IllegalArgumentException) {
                throw unrecognizedGuidelines()
            } catch (_: DateTimeException) {
                throw unrecognizedGuidelines()
            }
        val version = parsedVersion.copy(label = label?.trim()?.ifEmpty { null } ?: parsedVersion.label)
        if (validator.validate(version).isNotEmpty()) throw unrecognizedGuidelines()
        return InspectedStyleImport(format = format, sourceEdition = parsedVersion.label, version = version)
    }

    private fun unrecognizedGuidelines() =
        ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, backendText("backendStyleImportUnrecognized"))

    private companion object {
        const val MAX_IMPORT_FILE_BYTES = 12L * 1024 * 1024
        val EDITION_PATTERN = Regex("[0-9]{4}")
    }
}
