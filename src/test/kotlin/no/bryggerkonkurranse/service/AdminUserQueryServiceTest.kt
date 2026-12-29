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

class AdminUserQueryServiceTest {
    @Test
    fun `legacy user list uses the first bounded database page`() {
        val accounts = mockk<LocalAccountRepository>()
        every { accounts.findUserIdsPage(any(), any(), any(), any(), any(), any(), any(), any(), any()) } returns
            PageImpl(emptyList(), PageRequest.of(0, 100), 0)
        every { accounts.findAllWithAdminDataByUserIdIn(any()) } returns emptyList()

        val users = AdminUserQueryService(accounts).listUsers()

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
                PageRequest.of(0, 100),
            )
        }
    }

    @Test
    fun `normalizes page filters and sorting for the repository`() {
        val accounts = mockk<LocalAccountRepository>()
        val pageable = slot<org.springframework.data.domain.Pageable>()
        every {
            accounts.findUserIdsPage(any(), any(), any(), any(), any(), any(), any(), any(), capture(pageable))
        } returns PageImpl(emptyList(), PageRequest.of(0, 100), 0)
        every { accounts.findAllWithAdminDataByUserIdIn(any()) } returns emptyList()

        (val page, val size, val totalItems) =
            AdminUserQueryService(accounts)
                .listUsersPage(-4, 500, "  Ada ", "BREWER,JUDGE", "unknown", "DESC")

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
                any(),
            )
        }
    }

    @Test
    fun `no roles selection returns an empty page without querying accounts`() {
        val accounts = mockk<LocalAccountRepository>()

        (val page, val size, val totalItems) = AdminUserQueryService(accounts).listUsersPage(-2, 0, "", "ingen", "displayName", "asc")

        assertEquals(0, page)
        assertEquals(1, size)
        assertEquals(0, totalItems)
        verify(exactly = 0) { accounts.findUserIdsPage(any(), any(), any(), any(), any(), any(), any(), any(), any()) }
    }
}
