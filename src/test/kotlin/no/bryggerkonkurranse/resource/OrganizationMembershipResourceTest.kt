package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.ADMIN_USERS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.OrganizationMembershipWrite
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.service.OrganizationMembershipAdminService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import java.util.UUID

class OrganizationMembershipResourceTest {
    @Test
    fun `membership listing delegates with authenticated actor`() {
        val organizationId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val memberships = listOf(OrganizationMembershipWrite(UUID.randomUUID(), setOf(OrganizationRole.JUDGE)))
        val service =
            mockk<OrganizationMembershipAdminService> {
                every { memberships(organizationId, actorId) } returns memberships
            }
        val resource = OrganizationMembershipResource(service)

        assertSame(memberships, resource.memberships(organizationId, authentication(actorId)))

        verify { service.memberships(organizationId, actorId) }
    }

    @Test
    fun `membership update delegates body and authenticated actor`() {
        val organizationId = UUID.randomUUID()
        val actorId = UUID.randomUUID()
        val body = OrganizationMembershipWrite(UUID.randomUUID(), setOf(OrganizationRole.ADMIN))
        val service =
            mockk<OrganizationMembershipAdminService> {
                every { setMembership(organizationId, body, actorId) } returns Unit
            }
        val resource = OrganizationMembershipResource(service)

        resource.setMembership(organizationId, body, authentication(actorId))

        verify { service.setMembership(organizationId, body, actorId) }
    }

    @Test
    fun `membership routes retain their existing paths`() {
        val base =
            OrganizationMembershipResource::class.java
                .getAnnotation(RequestMapping::class.java)
                .value
                .single()
        val methods = OrganizationMembershipResource::class.java.declaredMethods.associateBy { it.name }
        val path = "/organizations/{organizationId}/memberships"

        assertEquals(ADMIN_USERS_API_PATH, base)
        assertEquals(
            path,
            methods
                .getValue("memberships")
                .getAnnotation(GetMapping::class.java)
                .value
                .single(),
        )
        assertEquals(
            path,
            methods
                .getValue("setMembership")
                .getAnnotation(PutMapping::class.java)
                .value
                .single(),
        )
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
}
