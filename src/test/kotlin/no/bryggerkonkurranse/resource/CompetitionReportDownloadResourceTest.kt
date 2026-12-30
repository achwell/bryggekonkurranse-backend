package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.service.CompetitionReportService
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import java.util.Locale
import java.util.UUID

class CompetitionReportDownloadResourceTest {
    @Test
    fun `competition report csv is delegated and returned as an attachment`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val csv = byteArrayOf(1, 2, 3)
        val reports =
            mockk<CompetitionReportService> {
                every { downloadCsv(competitionId, actorId) } returns csv
            }
        val resource = CompetitionReportDownloadResource(reports)

        val response = resource.downloadCompetitionReportCsv(competitionId, authentication(actorId))

        assertArrayEquals(csv, response.body)
        assertEquals(MediaType.parseMediaType("text/csv;charset=UTF-8"), response.headers.contentType)
        assertEquals("attachment; filename=konkurranserapport-$competitionId.csv", response.headers.getFirst("Content-Disposition"))
        verify { reports.downloadCsv(competitionId, actorId) }
    }

    @Test
    fun `competition report pdf is delegated with locale and returned as an attachment`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val pdf = byteArrayOf(4, 5, 6)
        val reports =
            mockk<CompetitionReportService> {
                every { downloadPdf(competitionId, actorId, Locale.ENGLISH) } returns pdf
            }
        val resource = CompetitionReportDownloadResource(reports)

        val response = resource.downloadCompetitionReport(competitionId, authentication(actorId), Locale.ENGLISH)

        assertArrayEquals(pdf, response.body)
        assertEquals(MediaType.APPLICATION_PDF, response.headers.contentType)
        assertEquals("attachment; filename=\"konkurranserapport-$competitionId.pdf\"", response.headers.getFirst("Content-Disposition"))
        verify { reports.downloadPdf(competitionId, actorId, Locale.ENGLISH) }
    }

    @Test
    fun `report routes remain under competition results`() {
        val basePath =
            CompetitionReportDownloadResource::class.java
                .getAnnotation(RequestMapping::class.java)
                .value
                .single()
        assertEquals("$COMPETITIONS_API_PATH/{competitionId}/results", basePath)
        assertEquals("/report.pdf", reportPath("downloadCompetitionReport", Locale::class.java))
        assertEquals("/report.csv", reportPath("downloadCompetitionReportCsv"))
    }

    private fun authentication(userId: UUID): Authentication {
        val sessionUser = mockk<SessionUser> { every { this@mockk.userId } returns userId }
        return mockk { every { this@mockk.principal } returns sessionUser }
    }

    private fun reportPath(
        methodName: String,
        vararg extraTypes: Class<*>,
    ): String =
        CompetitionReportDownloadResource::class.java
            .getDeclaredMethod(methodName, UUID::class.java, Authentication::class.java, *extraTypes)
            .getAnnotation(GetMapping::class.java)
            .value
            .single()
}
