package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.CompetitionArchiveAccessService
import no.bryggerkonkurranse.service.CompetitionListingService
import no.bryggerkonkurranse.service.CompetitionPageListingService
import no.bryggerkonkurranse.service.ListPageQuery
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.security.core.Authentication
import java.util.UUID

class CompetitionQueryResourceTest {
    @Test
    fun `competition page delegates the full query and actor identity`() {
        val actorId = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        val result = PagedList<no.bryggerkonkurranse.model.CompetitionDetails>(emptyList(), 2, 10, 0, 0)
        val query = slot<ListPageQuery>()
        val pages =
            mockk<CompetitionPageListingService> {
                every { listPage(actorId, organizationId, capture(query), true) } returns result
            }
        val resource = CompetitionQueryResource(mockk<CompetitionListingService>(), pages, mockk<CompetitionArchiveAccessService>())
        val authentication = authentication(actorId)

        val response = resource.listCompetitionsPage(authentication, organizationId, true, 2, 10, "date", "desc", "lager")

        assertEquals(result, response.body)
        assertEquals(ListPageQuery(2, 10, "date", "desc", "lager"), query.captured)
        verify { pages.listPage(actorId, organizationId, any(), true) }
    }

    private fun authentication(userId: UUID): Authentication {
        val principal = mockk<SessionUser> { every { this@mockk.userId } returns userId }
        return mockk { every { this@mockk.principal } returns principal }
    }
}
