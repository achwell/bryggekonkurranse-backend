package no.bryggerkonkurranse.repository

import jakarta.persistence.LockModeType
import no.bryggerkonkurranse.entity.LocalAccount
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface LocalAccountRepository : JpaRepository<LocalAccount, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from LocalAccount a where a.user.id = :userId")
    fun lockByUserId(
        @org.springframework.data.repository.query.Param("userId") userId: UUID,
    ): LocalAccount?

    @EntityGraph(
        attributePaths = ["user", "user.roles", "user.organizations", "user.organizations.organization", "user.judgeQualifications"],
    )
    fun findAllByOrderByUserDisplayNameAsc(): List<LocalAccount>

    @Suppress("ktlint:standard:max-line-length")
    @Query(
        value = """select a.user.id from LocalAccount a where (:includeDemoUsers = true or a.user.id not in :demoUserIds) and (:allOrganizations = true or (not exists (select r from User u join u.roles r where u.id = a.user.id and r = no.bryggerkonkurranse.model.Role.MASTER) and exists (select m from OrganizationMembership m where m.user.id = a.user.id and m.organization.id in :organizationIds) and not exists (select m from OrganizationMembership m where m.user.id = a.user.id and m.organization.id not in :organizationIds))) and (:search = '' or lower(a.user.displayName) like lower(concat('%', :search, '%')) or lower(a.user.profile.email) like lower(concat('%', :search, '%')) or lower(a.user.profile.firstName) like lower(concat('%', :search, '%')) or lower(a.user.profile.lastName) like lower(concat('%', :search, '%'))) and (:roleCount = 0 or exists (select r from User u join u.roles r where u.id = a.user.id and r in :roles) or exists (select m from OrganizationMembership m where m.user.id = a.user.id and m.role in :organizationRoles)) order by case when :sort = 'email' and :descending = true then a.user.profile.email end desc, case when :sort = 'email' and :descending = false then a.user.profile.email end asc, case when :sort <> 'email' and :descending = true then a.user.displayName end desc, case when :sort <> 'email' and :descending = false then a.user.displayName end asc, a.user.id""",
        countQuery = """select count(a) from LocalAccount a where (:includeDemoUsers = true or a.user.id not in :demoUserIds) and (:allOrganizations = true or (not exists (select r from User u join u.roles r where u.id = a.user.id and r = no.bryggerkonkurranse.model.Role.MASTER) and exists (select m from OrganizationMembership m where m.user.id = a.user.id and m.organization.id in :organizationIds) and not exists (select m from OrganizationMembership m where m.user.id = a.user.id and m.organization.id not in :organizationIds))) and (:search = '' or lower(a.user.displayName) like lower(concat('%', :search, '%')) or lower(a.user.profile.email) like lower(concat('%', :search, '%')) or lower(a.user.profile.firstName) like lower(concat('%', :search, '%')) or lower(a.user.profile.lastName) like lower(concat('%', :search, '%'))) and (:roleCount = 0 or exists (select r from User u join u.roles r where u.id = a.user.id and r in :roles) or exists (select m from OrganizationMembership m where m.user.id = a.user.id and m.role in :organizationRoles))""",
    )
    fun findUserIdsPage(
        @org.springframework.data.repository.query.Param("search") search: String,
        @org.springframework.data.repository.query.Param("roleCount") roleCount: Int,
        @org.springframework.data.repository.query.Param("roles") roles: Set<no.bryggerkonkurranse.model.Role>,
        @org.springframework.data.repository.query.Param("organizationRoles") organizationRoles:
            Set<no.bryggerkonkurranse.model.OrganizationRole>,
        @org.springframework.data.repository.query.Param("sort") sort: String,
        @org.springframework.data.repository.query.Param("descending") descending: Boolean,
        @org.springframework.data.repository.query.Param("includeDemoUsers") includeDemoUsers: Boolean,
        @org.springframework.data.repository.query.Param("demoUserIds") demoUserIds: Set<UUID>,
        @org.springframework.data.repository.query.Param("organizationIds") organizationIds: Set<UUID>,
        @org.springframework.data.repository.query.Param("allOrganizations") allOrganizations: Boolean,
        pageable: Pageable,
    ): Page<UUID>

    @EntityGraph(
        attributePaths = ["user", "user.roles", "user.organizations", "user.organizations.organization", "user.judgeQualifications"],
    )
    @Query("select a from LocalAccount a where a.user.id in :userIds")
    fun findAllWithAdminDataByUserIdIn(
        @org.springframework.data.repository.query.Param("userIds") userIds: Collection<UUID>,
    ): List<LocalAccount>

    @EntityGraph(attributePaths = ["user", "user.roles", "user.organizations", "user.organizations.organization"])
    fun findByUserId(userId: UUID): LocalAccount?

    @Query("select a.user.id from LocalAccount a where a.resetTokenHash = :hash")
    fun findUserIdByResetTokenHash(hash: String): UUID?

    @Query("select a.user.id from LocalAccount a where a.user.profile.email = :email")
    fun findUserIdByEmail(email: String): UUID?

    @EntityGraph(attributePaths = ["user", "user.roles", "user.organizations", "user.organizations.organization"])
    @Query("select a from LocalAccount a where a.user.profile.email = :email")
    fun findByEmail(email: String): LocalAccount?
}
