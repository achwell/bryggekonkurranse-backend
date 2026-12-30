package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.CompetitionResultsPreview
import no.bryggerkonkurranse.service.CompetitionResultPublicationService
import no.bryggerkonkurranse.service.CompetitionResultsPreviewService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import java.util.UUID

class CompetitionResultsPublicationResourceTest {
    @Test
    fun `preview delegates the authenticated actor and disables caching`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val preview = CompetitionResultsPreview(emptyList(), 0, 0, emptyList())
        val previews =
            mockk<CompetitionResultsPreviewService> {
                every { preview(competitionId, actorId) } returns preview
            }
        val resource = CompetitionResultsPublicationResource(previews, mockk())

        val response = resource.previewCompetitionResults(competitionId, authentication(actorId))

        assertSame(preview, response.body)
        assertTrue(
            response.headers.cacheControl
                .orEmpty()
                .contains("no-store"),
        )
        verify(exactly = 1) { previews.preview(competitionId, actorId) }
    }

    @Test
    fun `publish delegates the authenticated actor`() {
        val competitionId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val publications = mockk<CompetitionResultPublicationService>(relaxed = true)
        val resource = CompetitionResultsPublicationResource(mockk(), publications)

        resource.publishCompetitionResults(competitionId, authentication(actorId))

        verify(exactly = 1) { publications.publish(competitionId, actorId) }
    }

    @Test
    fun `publication routes stay within competition results`() {
        val resource = CompetitionResultsPublicationResource::class.java
        val base = resource.getAnnotation(RequestMapping::class.java).value.single()
        val methods = resource.declaredMethods.associateBy { it.name }

        assertEquals("$COMPETITIONS_API_PATH/{competitionId}/results", base)
        assertEquals(
            "/preview",
            methods
                .getValue("previewCompetitionResults")
                .getAnnotation(GetMapping::class.java)
                .value
                .single(),
        )
        assertEquals(
            "/publish",
            methods
                .getValue("publishCompetitionResults")
                .getAnnotation(PostMapping::class.java)
                .value
                .single(),
        )
    }

    private fun authentication(userId: UUID): Authentication {
        val principal =
            mockk<SessionUser> {
                every { this@mockk.userId } returns userId
            }
        return mockk {
            every { this@mockk.principal } returns principal
        }
    }
}
