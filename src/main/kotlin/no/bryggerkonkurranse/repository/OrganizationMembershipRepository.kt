package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.model.OrganizationRole
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import org.springframework.data.repository.query.Param
import java.util.UUID

interface OrganizationMembershipRow {
    val userId: UUID
    val role: OrganizationRole?
}

interface OrganizationMembershipRepository : Repository<OrganizationMembership, UUID> {
    @Query(
        "select m.user.id as userId, m.role as role from OrganizationMembership m where m.organization.id = :organizationId order by m.user.displayName, m.user.id",
    )
    fun findRowsByOrganizationId(
        @Param("organizationId") organizationId: UUID,
    ): List<OrganizationMembershipRow>
}
