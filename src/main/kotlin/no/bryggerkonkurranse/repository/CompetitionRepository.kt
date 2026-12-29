package no.bryggerkonkurranse.repository

import jakarta.persistence.LockModeType
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface CompetitionRepository : JpaRepository<Competition, UUID> {
    @Query(
        value = """
            select c.id from Competition c
            where (:master = true or c.openToAllBrewers = true or c.organization.id in (:organizationIds))
                and (c.organization is null or c.organization.locked = false)
                and (:master = true or (:demoActor = true and c.organization.id = :demoOrganizationId)
                    or (:demoActor = false and (c.organization is null or c.organization.id <> :demoOrganizationId)))
                and (:organizationId is null or :master = true or c.openToAllBrewers = true or c.organization.id = :organizationId)
                and (:search = '' or lower(c.name) like lower(concat('%', :search, '%')))
                and (:archived is null or (:archived = true and c.status = no.bryggerkonkurranse.model.CompetitionStatus.ARCHIVED)
                    or (:archived = false and c.status <> no.bryggerkonkurranse.model.CompetitionStatus.ARCHIVED))
                and (
                    c.status <> no.bryggerkonkurranse.model.CompetitionStatus.ARCHIVED or :master = true
                    or c.organization.id in (:adminOrganizationIds)
                    or exists (select e.id from BeerEntry e where e.competition.id = c.id and e.brewer.id = :actorId)
                    or exists (select a.id from JudgingAssignment a where a.entry.competition.id = c.id and a.judge.id = :actorId)
                )
            """,
        countQuery = """
            select count(c.id) from Competition c
            where (:master = true or c.openToAllBrewers = true or c.organization.id in (:organizationIds))
                and (c.organization is null or c.organization.locked = false)
                and (:master = true or (:demoActor = true and c.organization.id = :demoOrganizationId)
                    or (:demoActor = false and (c.organization is null or c.organization.id <> :demoOrganizationId)))
                and (:organizationId is null or :master = true or c.openToAllBrewers = true or c.organization.id = :organizationId)
                and (:search = '' or lower(c.name) like lower(concat('%', :search, '%')))
                and (:archived is null or (:archived = true and c.status = no.bryggerkonkurranse.model.CompetitionStatus.ARCHIVED)
                    or (:archived = false and c.status <> no.bryggerkonkurranse.model.CompetitionStatus.ARCHIVED))
                and (
                    c.status <> no.bryggerkonkurranse.model.CompetitionStatus.ARCHIVED or :master = true
                    or c.organization.id in (:adminOrganizationIds)
                    or exists (select e.id from BeerEntry e where e.competition.id = c.id and e.brewer.id = :actorId)
                    or exists (select a.id from JudgingAssignment a where a.entry.competition.id = c.id and a.judge.id = :actorId)
                )
            """,
    )
    fun findVisiblePageIds(
        @Param("master") master: Boolean,
        @Param("organizationIds") organizationIds: Set<UUID>,
        @Param("adminOrganizationIds") adminOrganizationIds: Set<UUID>,
        @Param("organizationId") organizationId: UUID?,
        @Param("demoActor") demoActor: Boolean,
        @Param("demoOrganizationId") demoOrganizationId: UUID,
        @Param("actorId") actorId: UUID,
        @Param("search") search: String,
        @Param("archived") archived: Boolean?,
        pageable: Pageable,
    ): Page<UUID>

    @EntityGraph(attributePaths = ["styleVersions", "styleVersions.guideline", "organization"])
    @Query("select distinct c from Competition c where c.id in :ids")
    fun findDetailsByIds(
        @Param("ids") ids: Collection<UUID>,
    ): List<Competition>

    @EntityGraph(attributePaths = ["styleVersions", "styleVersions.guideline"])
    fun findAllByOrderByNameAsc(): List<Competition>

    @EntityGraph(attributePaths = ["organization"])
    @Query(
        """
        select c from Competition c
        left join c.organization organization
        where c.status = :status
            and (organization is null or organization.locked = false)
            and (:master = true or (:demoActor = true and organization.id = :demoOrganizationId)
                or (:demoActor = false and (organization is null or organization.id <> :demoOrganizationId)))
            and (:master = true or c.openToAllBrewers = true
                or (:organizationId is not null and organization.id = :organizationId))
        order by c.name asc
        """,
    )
    fun findVisibleArchivedForAccess(
        @Param("status") status: CompetitionStatus,
        @Param("master") master: Boolean,
        @Param("organizationId") organizationId: UUID?,
        @Param("demoActor") demoActor: Boolean,
        @Param("demoOrganizationId") demoOrganizationId: UUID,
    ): List<Competition>

    @EntityGraph(attributePaths = ["styleVersions", "styleVersions.guideline", "organization"])
    fun findDetailsById(id: UUID): Competition?

    @Query("select distinct c from Competition c left join fetch c.organization left join fetch c.coOrganizers where c.id = :id")
    fun findWithOrganization(id: UUID): Competition?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Competition c where c.id = :id")
    fun lockById(id: UUID): Competition?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select distinct c from Competition c left join fetch c.organization left join fetch c.coOrganizers where c.id = :id")
    fun lockByIdWithOrganization(id: UUID): Competition?
}
