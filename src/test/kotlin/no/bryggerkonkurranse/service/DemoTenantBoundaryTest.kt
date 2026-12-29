package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import no.bryggerkonkurranse.entity.User
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class DemoTenantBoundaryTest {
    @Test
    fun `recognizes fixture accounts by the reserved fixture id prefix`() {
        val fixture = mockk<User> { every { id } returns UUID.fromString("e1000000-0000-4000-8000-000000000001") }
        val regular = mockk<User> { every { id } returns UUID.randomUUID() }

        assertEquals(true, DemoTenantBoundary.isDemoFixtureUser(fixture))
        assertEquals(false, DemoTenantBoundary.isDemoFixtureUser(regular))
    }

    @Test
    fun `rejects crossing between demo and non demo organization boundaries`() {
        val demoOrganizationId = DemoTenantBoundary.demoOrganizationId
        val otherOrganizationId = UUID.randomUUID()

        assertThrows(ResponseStatusException::class.java) {
            DemoTenantBoundary.requireSameTenant(demoOrganizationId, otherOrganizationId)
        }.also { assertEquals(HttpStatus.FORBIDDEN, it.statusCode) }
        assertThrows(ResponseStatusException::class.java) {
            DemoTenantBoundary.requireSameTenant(otherOrganizationId, demoOrganizationId)
        }.also { assertEquals(HttpStatus.FORBIDDEN, it.statusCode) }
    }
}
