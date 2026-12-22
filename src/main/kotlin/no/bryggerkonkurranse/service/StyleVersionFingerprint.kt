package no.bryggerkonkurranse.service

import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.security.MessageDigest
import java.util.HexFormat

@Component
class StyleVersionFingerprint(
    private val json: ObjectMapper,
) {
    fun digest(value: Any): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(value)))

    fun entityTag(value: Any): String = "\"${digest(value)}\""
}
