package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.service.ClosedRoundJudgeSheetDownloadService
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.RequestMapping
import java.util.Locale
import java.util.UUID

class ClosedRoundJudgeSheetDownloadResourceTest {
    @Test
    fun `closed round sheet uses requested language and delegates access to its download service`() {
        val competitionId = UUID.randomUUID()
        val roundId = UUID.randomUUID()
        val entryId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val pdf = byteArrayOf(4, 5, 6)
        val service =
            mockk<ClosedRoundJudgeSheetDownloadService> {
                every { download(competitionId, roundId, entryId, actorId, Locale.ENGLISH) } returns pdf
            }
        val resource = ClosedRoundJudgeSheetDownloadResource(service)

        val response =
            resource.downloadClosedRoundJudgeSheets(competitionId, roundId, entryId, authentication(actorId), "en", Locale.FRENCH)

        assertArrayEquals(pdf, response.body)
        assertEquals(MediaType.APPLICATION_PDF, response.headers.contentType)
        assertEquals("attachment; filename=\"dommerskjema-$entryId.pdf\"", response.headers.getFirst("Content-Disposition"))
        assertEquals("$COMPETITIONS_API_PATH/{competitionId}/results", route())
        verify(exactly = 1) { service.download(competitionId, roundId, entryId, actorId, Locale.ENGLISH) }
    }

    private fun authentication(userId: UUID): Authentication {
        val sessionUser =
            mockk<SessionUser> {
                every { this@mockk.userId } returns userId
            }
        return mockk {
            every { this@mockk.principal } returns sessionUser
        }
    }

    private fun route(): String =
        ClosedRoundJudgeSheetDownloadResource::class.java
            .getAnnotation(RequestMapping::class.java)
            .value
            .single()
}
