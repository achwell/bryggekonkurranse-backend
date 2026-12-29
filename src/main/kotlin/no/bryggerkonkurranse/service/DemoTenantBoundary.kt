package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.User
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

internal object DemoTenantBoundary {
    const val DEMO_ORGANIZATION_ID_TEXT = "00000000-0000-0000-0000-000000000001"
    const val DEMO_FIXTURE_USER_ID_PREFIX = "e1000000-0000-4000-8000-"
    const val DEMO_RESET_LOCK_NAME = "brygge-demo-data-reset"
    val demoOrganizationId: UUID = UUID.fromString(DEMO_ORGANIZATION_ID_TEXT)
    val demoFixtureUserIds: Set<UUID> =
        (1..20)
            .map { sequence ->
                UUID.fromString("$DEMO_FIXTURE_USER_ID_PREFIX${sequence.toString().padStart(12, '0')}")
            }.toSet()

    fun isDemoOrganization(organizationId: UUID?): Boolean = organizationId == demoOrganizationId

    fun isDemoFixtureUser(user: User): Boolean = isDemoFixtureUserId(user.id)

    fun isDemoFixtureUserId(userId: UUID?): Boolean = userId?.toString()?.startsWith(DEMO_FIXTURE_USER_ID_PREFIX) == true

    fun requireUserInMatchingTenant(
        user: User,
        organizationId: UUID?,
    ) {
        if (isDemoFixtureUser(user) != isDemoOrganization(organizationId)) forbidden()
    }

    fun requireSameTenant(
        sourceOrganizationId: UUID?,
        targetOrganizationId: UUID?,
    ) {
        if (isDemoOrganization(sourceOrganizationId) != isDemoOrganization(targetOrganizationId)) forbidden()
    }

    fun forbidden(): Nothing = throw ResponseStatusException(HttpStatus.FORBIDDEN)

    fun notFound(): Nothing = throw ResponseStatusException(HttpStatus.NOT_FOUND)
}
