package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.BeerEntryQueryService
import no.bryggerkonkurranse.service.ListPageQuery
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.security.core.Authentication
import java.util.UUID

class BeerEntryQueryResourceTest {
    @Test
    fun `entry page forwards brewer identity and requested page`() {
        val competitionId = UUID.randomUUID()
        val brewerId = UUID.randomUUID()
        val result = PagedList<no.bryggerkonkurranse.model.BeerEntryDetails>(emptyList(), 1, 5, 0, 0)
        val query = slot<ListPageQuery>()
        val service =
            mockk<BeerEntryQueryService> {
                every { listPage(competitionId, brewerId, capture(query)) } returns result
            }
        val resource = BeerEntryQueryResource(service)
        val principal = mockk<SessionUser> { every { this@mockk.userId } returns brewerId }
        val authentication = mockk<Authentication> { every { this@mockk.principal } returns principal }

        val response = resource.listBeerEntriesPage(competitionId, authentication, 1, 5, "style", "desc", "pale")

        assertEquals(result, response.body)
        assertEquals(ListPageQuery(1, 5, "style", "desc", "pale"), query.captured)
        verify { service.listPage(competitionId, brewerId, any()) }
    }
}
