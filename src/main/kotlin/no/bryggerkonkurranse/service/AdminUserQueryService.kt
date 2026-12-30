package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.mapper.toAdminUser
import no.bryggerkonkurranse.model.AdminUser
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class AdminUserQueryService(
    private val accounts: LocalAccountRepository,
    private val organizationUserAccess: OrganizationUserAccessService,
) {
    fun listUsers(actorId: UUID): List<AdminUser> = listUsersPage(0, 100, "", "", "displayName", "asc", actorId).items

    fun listUsersPage(
        page: Int,
        size: Int,
        search: String,
        roles: String,
        sort: String,
        direction: String,
        actorId: UUID,
    ): PagedList<AdminUser> {
        val safePage = ListPageQuery(page).pageIndex()
        val safeSize = size.coerceIn(1, 100)
        if (roles == "ingen") return PagedList(emptyList(), safePage, safeSize, 0, 0)
        val scope = organizationUserAccess.scopeFor(actorId)

        val selectedRoles = roles.split(',').mapNotNull { value -> Role.entries.firstOrNull { it.name == value } }.toSet()
        val selectedOrganizationRoles =
            roles.split(',').mapNotNull { value -> OrganizationRole.entries.firstOrNull { it.name == value } }.toSet()
        val roleParameter = selectedRoles.ifEmpty { setOf(Role.BREWER) }
        val organizationRoleParameter = selectedOrganizationRoles.ifEmpty { setOf(OrganizationRole.ADMIN) }
        val result =
            accounts.findUserIdsPage(
                search.trim(),
                selectedRoles.size + selectedOrganizationRoles.size,
                roleParameter,
                organizationRoleParameter,
                sort.takeIf { it in setOf("displayName", "email") } ?: "displayName",
                direction.equals("desc", ignoreCase = true),
                scope.allOrganizations || scope.organizationIds.all(DemoTenantBoundary::isDemoOrganization),
                DemoTenantBoundary.demoFixtureUserIds,
                scope.organizationIds.ifEmpty { setOf(DemoTenantBoundary.demoOrganizationId) },
                scope.allOrganizations,
                PageRequest.of(safePage, safeSize),
            )
        val byId = accounts.findAllWithAdminDataByUserIdIn(result.content).associateBy { checkNotNull(it.user.id) }
        return PagedList(
            items = result.content.mapNotNull(byId::get).map { it.toAdminUser() },
            page = result.number,
            size = result.size,
            totalItems = result.totalElements,
            totalPages = result.totalPages,
        )
    }
}
