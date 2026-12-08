package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.model.JudgeQualification
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.context.i18n.LocaleContextHolder
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Locale

class JudgeQualificationValidationTest {
    private val messages = Messages()

    @Test
    fun `accepts one or more real qualifications`() {
        assertEquals(setOf(JudgeQualification.BJCP), validateJudgeQualifications(listOf(JudgeQualification.BJCP)))
        assertEquals(
            setOf(JudgeQualification.BJCP, JudgeQualification.NORBRYGG),
            validateJudgeQualifications(listOf(JudgeQualification.BJCP, JudgeQualification.NORBRYGG)),
        )
    }

    @Test
    fun `rejects empty and duplicate qualifications with required message`() {
        for (qualifications in listOf(emptyList(), listOf(JudgeQualification.BJCP, JudgeQualification.BJCP))) {
            val error = assertThrows(ResponseStatusException::class.java) { validateJudgeQualifications(qualifications) }
            assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
            assertEquals(messages.text(Locale.forLanguageTag("nb"), "backendQualificationRequired"), error.reason)
        }
    }

    @Test
    fun `not certified must be exclusive`() {
        val error =
            assertThrows(ResponseStatusException::class.java) {
                validateJudgeQualifications(listOf(JudgeQualification.NOT_CERTIFIED, JudgeQualification.BJCP))
            }
        assertEquals(HttpStatus.BAD_REQUEST, error.statusCode)
        assertEquals(messages.text(Locale.forLanguageTag("nb"), "backendQualificationExclusive"), error.reason)
    }

    @Test
    fun `validation messages follow English locale`() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("en"))
        try {
            val required =
                assertThrows(ResponseStatusException::class.java) {
                    validateJudgeQualifications(emptyList())
                }
            assertEquals(messages.text(Locale.forLanguageTag("en"), "backendQualificationRequired"), required.reason)

            val exclusive =
                assertThrows(ResponseStatusException::class.java) {
                    validateJudgeQualifications(listOf(JudgeQualification.NOT_CERTIFIED, JudgeQualification.BJCP))
                }
            assertEquals(messages.text(Locale.forLanguageTag("en"), "backendQualificationExclusive"), exclusive.reason)
        } finally {
            LocaleContextHolder.resetLocaleContext()
        }
    }
}
