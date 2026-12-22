package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.model.CompetitionArchiveAccess
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.CompetitionArchiveAccessService
import no.bryggerkonkurranse.service.CompetitionListingService
import no.bryggerkonkurranse.service.CompetitionPageListingService
import no.bryggerkonkurranse.service.ListPageQuery
import no.bryggerkonkurranse.util.userId
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping(COMPETITIONS_API_PATH, version = AUTH_VERSION)
class CompetitionQueryResource(
    private val listings: CompetitionListingService,
    private val pages: CompetitionPageListingService,
    private val archiveAccess: CompetitionArchiveAccessService,
) {
    @GetMapping
    @Operation(summary = "List competitions available to the current user")
    fun listCompetitions(
        authentication: Authentication,
        @RequestParam(required = false) organizationId: UUID?,
    ): ResponseEntity<List<CompetitionDetails>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(listings.list(authentication.userId, organizationId))

    @GetMapping("/page")
    @Operation(summary = "List a page of competitions available to the current user")
    fun listCompetitionsPage(
        authentication: Authentication,
        @RequestParam(required = false) organizationId: UUID?,
        @RequestParam(required = false) archived: Boolean?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(defaultValue = "name") sort: String,
        @RequestParam(defaultValue = "asc") direction: String,
        @RequestParam(defaultValue = "") search: String,
    ): ResponseEntity<PagedList<CompetitionDetails>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            pages.listPage(
                actorId = authentication.userId,
                organizationId = organizationId,
                query = ListPageQuery(page, size, sort, direction, search),
                archived = archived,
            ),
        )

    @GetMapping("/archive-access")
    @Operation(summary = "List archived competition access for the current user")
    fun listArchiveAccess(
        authentication: Authentication,
        @RequestParam(required = false) organizationId: UUID?,
    ): ResponseEntity<List<CompetitionArchiveAccess>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(archiveAccess.archiveAccess(authentication.userId, organizationId))

    @GetMapping("/my-judge-assignments")
    @Operation(summary = "List competition ids with a judge assignment for the current user")
    fun listMyJudgeAssignments(authentication: Authentication): ResponseEntity<Set<UUID>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(listings.judgeAssignmentCompetitionIds(authentication.userId))

    @GetMapping("/{id}")
    @Operation(summary = "Get a competition")
    fun getCompetition(
        @PathVariable id: UUID,
        authentication: Authentication,
    ): ResponseEntity<CompetitionDetails> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(listings.get(id, authentication.userId))
}
