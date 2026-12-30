package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.ADMIN_USERS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.AdminUserQueryService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.RequestMapping

class AdminUserQueryResourceTest {
    @Test
    fun `demo admins can see users in their tenant`() {
        val authentication =
            mockk<Authentication> {
                every { authorities } returns emptyList()
                every { principal } returns
                    SessionUser(
                        java.util.UUID.fromString("e1000000-0000-4000-8000-000000000017"),
                        "demo-admin@example.test",
                        "",
                        "",
                        emptyList(),
                    )
            }
        val queries = mockk<AdminUserQueryService> { every { listUsers(any()) } returns emptyList() }

        val response = AdminUserQueryResource(queries).listUsers(authentication)

        assertEquals(emptyList<no.bryggerkonkurranse.model.AdminUser>(), response.body)
        verify { queries.listUsers(java.util.UUID.fromString("e1000000-0000-4000-8000-000000000017")) }
    }

    @Test
    fun `paged user query forwards all filters and ordering`() {
        val result = PagedList<no.bryggerkonkurranse.model.AdminUser>(emptyList(), 2, 10, 0, 0)
        val actorId = java.util.UUID.randomUUID()
        val authentication =
            mockk<Authentication> {
                every { authorities } returns emptyList()
                every { principal } returns SessionUser(actorId, "regular-admin", "", "", emptyList())
            }
        val queries =
            mockk<AdminUserQueryService> {
                every { listUsersPage(2, 10, "Maja", "JUDGE", "email", "desc", actorId) } returns result
            }

        val response = AdminUserQueryResource(queries).listUsersPage(authentication, 2, 10, "Maja", "JUDGE", "email", "desc")

        assertEquals(result, response.body)
        assertEquals(
            ADMIN_USERS_API_PATH,
            AdminUserQueryResource::class.java
                .getAnnotation(RequestMapping::class.java)
                .value
                .single(),
        )
        verify { queries.listUsersPage(2, 10, "Maja", "JUDGE", "email", "desc", actorId) }
    }
}
