package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.ADMIN_USERS_API_PATH
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.AdminUserQueryService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.web.bind.annotation.RequestMapping

class AdminUserQueryResourceTest {
    @Test
    fun `paged user query forwards all filters and ordering`() {
        val result = PagedList<no.bryggerkonkurranse.model.AdminUser>(emptyList(), 2, 10, 0, 0)
        val queries = mockk<AdminUserQueryService> {
            every { listUsersPage(2, 10, "Maja", "JUDGE", "email", "desc") } returns result
        }

        val response = AdminUserQueryResource(queries).listUsersPage(2, 10, "Maja", "JUDGE", "email", "desc")

        assertEquals(result, response.body)
        assertEquals(ADMIN_USERS_API_PATH, AdminUserQueryResource::class.java.getAnnotation(RequestMapping::class.java).value.single())
        verify { queries.listUsersPage(2, 10, "Maja", "JUDGE", "email", "desc") }
    }
}
