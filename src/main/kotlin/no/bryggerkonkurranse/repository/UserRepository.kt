package no.bryggerkonkurranse.repository

import jakarta.persistence.LockModeType
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface UserRepository : JpaRepository<User, UUID> {
    @EntityGraph(attributePaths = ["roles"])
    fun findWithRolesById(id: UUID): User?

    @EntityGraph(attributePaths = ["roles", "organizations.organization"])
    fun findWithRolesAndOrganizationsById(id: UUID): User?

    @EntityGraph(attributePaths = ["roles", "organizations.organization", "judgeQualifications"])
    @Query("select u from User u where u.id = :id")
    fun findForJudgingAssignmentsById(
        @Param("id") id: UUID,
    ): User?

    @Query(
        "select distinct u from User u join u.organizations m where m.role = :role and m.organization.id = :organizationId order by u.displayName, u.id",
    )
    fun findAllWithOrganizationRole(
        role: OrganizationRole,
        organizationId: UUID,
    ): List<User>

    @Query(
        "select distinct u from User u join u.organizations m where m.role = :role and m.organization.id = :organizationId and u.id in :ids",
    )
    fun findAllWithOrganizationRoleAndIdIn(
        role: OrganizationRole,
        organizationId: UUID,
        ids: Collection<UUID>,
    ): List<User>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    fun lockById(id: UUID): User?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = ["roles", "organizations.organization"])
    @Query("select u from User u where u.id = :id")
    fun lockWithRolesAndOrganizationsById(
        @Param("id") id: UUID,
    ): User?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = ["roles", "organizations.organization", "judgeQualifications"])
    @Query("select u from User u where u.id = :id")
    fun lockForJudgingReviewById(
        @Param("id") id: UUID,
    ): User?
}
