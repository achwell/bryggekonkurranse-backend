package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import java.util.UUID

class AdminUserQueryServiceTest {
    @Test
    fun `legacy user list uses the first bounded database page and actor scope`() {
        val accounts = mockk<LocalAccountRepository>()
        val actorId = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        val scope =
            mockk<OrganizationUserAccessService> { every { scopeFor(actorId) } returns OrganizationUserScope(setOf(organizationId), false) }
        every { accounts.findUserIdsPage(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            PageImpl(emptyList(), PageRequest.of(0, 100), 0)
        every { accounts.findAllWithAdminDataByUserIdIn(any()) } returns emptyList()

        val users = AdminUserQueryService(accounts, scope).listUsers(actorId)

        assertEquals(emptyList<Any>(), users)
        verify {
            accounts.findUserIdsPage(
                "",
                0,
                any(),
                any(),
                "displayName",
                false,
                false,
                DemoTenantBoundary.demoFixtureUserIds,
                setOf(organizationId),
                false,
                PageRequest.of(0, 100),
            )
        }
    }

    @Test
    fun `normalizes page filters and sorting for the repository`() {
        val accounts = mockk<LocalAccountRepository>()
        val organizationId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val scope =
            mockk<OrganizationUserAccessService> {
                every { scopeFor(actorId) } returns OrganizationUserScope(setOf(organizationId), false)
            }
        val pageable = slot<org.springframework.data.domain.Pageable>()
        every {
            accounts.findUserIdsPage(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), capture(pageable))
        } returns PageImpl(emptyList(), PageRequest.of(0, 100), 0)
        every { accounts.findAllWithAdminDataByUserIdIn(any()) } returns emptyList()

        (val page, val size, val totalItems) =
            AdminUserQueryService(accounts, scope)
                .listUsersPage(-4, 500, "  Ada ", "BREWER,JUDGE", "unknown", "DESC", actorId)

        assertEquals(0, page)
        assertEquals(100, size)
        assertEquals(0, totalItems)
        assertEquals(PageRequest.of(0, 100), pageable.captured)
        verify {
            accounts.findUserIdsPage(
                "Ada",
                2,
                setOf(Role.BREWER),
                setOf(OrganizationRole.JUDGE),
                "displayName",
                true,
                false,
                DemoTenantBoundary.demoFixtureUserIds,
                setOf(organizationId),
                false,
                any(),
            )
        }
    }

    @Test
    fun `no roles selection returns an empty page without querying accounts`() {
        val accounts = mockk<LocalAccountRepository>()
        val scope = mockk<OrganizationUserAccessService>(relaxed = true)

        (val page, val size, val totalItems) =
            AdminUserQueryService(accounts, scope).listUsersPage(-2, 0, "", "ingen", "displayName", "asc", UUID.randomUUID())

        assertEquals(0, page)
        assertEquals(1, size)
        assertEquals(0, totalItems)
        verify(exactly = 0) { accounts.findUserIdsPage(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) }
    }
}
