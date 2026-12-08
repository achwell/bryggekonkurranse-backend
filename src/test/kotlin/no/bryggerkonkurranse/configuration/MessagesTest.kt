package no.bryggerkonkurranse.configuration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

class MessagesTest {
    @Test
    fun `catalog accepts language variants and defaults to Norwegian`() {
        val messages = Messages()
        for ((language, expected) in listOf(
            "en" to "Sign in",
            "en-GB" to "Sign in",
            "en-US" to "Sign in",
            "EN_us" to "Sign in",
            "nb" to "Logg inn",
            "nb-NO" to "Logg inn",
            "no" to "Logg inn",
            "nn-NO" to "Logg inn",
            "" to "Logg inn",
            "fr-FR" to "Logg inn",
            "enough" to "Logg inn",
            "en--GB" to "Logg inn",
        )) {
            assertEquals(
                expected,
                messages
                    .catalog(language)
                    .required("common")
                    .required("signIn")
                    .asString(),
                language,
            )
        }
    }

    @Test
    fun `text uses the same language selection`() {
        val messages = Messages()
        for ((tag, expected) in listOf(
            "en-GB" to "Sign in",
            "en-US" to "Sign in",
            "nb-NO" to "Logg inn",
            "no-NO" to "Logg inn",
            "nn-NO" to "Logg inn",
            "fr-FR" to "Logg inn",
        )) {
            assertEquals(expected, messages.text(Locale.forLanguageTag(tag), "signIn"), tag)
        }
    }
}
