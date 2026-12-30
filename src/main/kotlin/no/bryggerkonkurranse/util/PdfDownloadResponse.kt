package no.bryggerkonkurranse.util

import no.bryggerkonkurranse.configuration.SessionUser
import org.springframework.http.CacheControl
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.server.ResponseStatusException
import java.util.Locale
import java.util.UUID

val Authentication.userId: UUID
    get() = (principal as SessionUser).userId

fun pdfLocale(
    lang: String?,
    locale: Locale,
): Locale =
    when (lang) {
        null -> locale
        "nb" -> Locale.forLanguageTag("nb")
        "en" -> Locale.ENGLISH
        else -> throw ResponseStatusException(HttpStatus.BAD_REQUEST)
    }

fun pdfAttachment(
    pdf: ByteArray,
    filename: String,
): ResponseEntity<ByteArray> =
    ResponseEntity
        .ok()
        .contentType(MediaType.APPLICATION_PDF)
        .cacheControl(CacheControl.noStore())
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition
                .attachment()
                .filename(filename)
                .build()
                .toString(),
        ).body(pdf)
