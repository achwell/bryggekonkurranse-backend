package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.CompetitionArchiveAccess
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionOrganizers
import no.bryggerkonkurranse.model.CompetitionOrganizersWrite
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.CompetitionListingService
import no.bryggerkonkurranse.service.CompetitionOrganizerService
import no.bryggerkonkurranse.service.CompetitionDeletionService
import no.bryggerkonkurranse.service.CompetitionCreationService
import no.bryggerkonkurranse.service.CompetitionUpdateService
import no.bryggerkonkurranse.service.ListPageQuery
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping(COMPETITIONS_API_PATH, version = AUTH_VERSION)
class CompetitionResource(
    private val competitionOrganizers: CompetitionOrganizerService,
    private val competitionDeletion: CompetitionDeletionService,
    private val competitionCreation: CompetitionCreationService,
    private val competitionUpdate: CompetitionUpdateService,
    private val competitionListings: CompetitionListingService,
) {
    @GetMapping
    @Operation(summary = "List competitions available to the current user")
    fun listCompetitions(
        authentication: Authentication,
        @RequestParam(required = false) organizationId: UUID?,
    ): ResponseEntity<List<CompetitionDetails>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(competitionListings.list(actorId = authentication.userId, organizationId = organizationId))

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
            competitionListings.listPage(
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
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(competitionListings.archiveAccess(actorId = authentication.userId, organizationId = organizationId))

    @GetMapping("/my-judge-assignments")
    @Operation(summary = "List competition ids with a judge assignment for the current user")
    fun listMyJudgeAssignments(authentication: Authentication): ResponseEntity<Set<UUID>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(competitionListings.judgeAssignmentCompetitionIds(authentication.userId))

    @GetMapping("/{id}")
    @Operation(summary = "Get a competition")
    fun getCompetition(
        @PathVariable id: UUID,
        authentication: Authentication,
    ): ResponseEntity<CompetitionDetails> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(competitionListings.get(id = id, actorId = authentication.userId))

    @PostMapping
    @Operation(summary = "Create a competition")
    @ResponseStatus(HttpStatus.CREATED)
    fun createCompetition(
        authentication: Authentication,
        @Valid @RequestBody body: CompetitionWrite,
    ): CompetitionDetails = competitionCreation.create(actorId = authentication.userId, body = body)

    @PutMapping("/{id}")
    @Operation(summary = "Update a competition")
    fun updateCompetition(
        authentication: Authentication,
        @PathVariable id: UUID,
        @Valid @RequestBody body: CompetitionWrite,
    ): CompetitionDetails = competitionUpdate.update(id = id, actorId = authentication.userId, body = body)

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a competition")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteCompetition(
        authentication: Authentication,
        @PathVariable id: UUID,
    ) = competitionDeletion.delete(id = id, actorId = authentication.userId)

    @GetMapping("/{id}/organizers")
    @Operation(summary = "List organizers for a competition")
    fun getCompetitionOrganizers(
        authentication: Authentication,
        @PathVariable id: UUID,
    ): ResponseEntity<CompetitionOrganizers> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(competitionOrganizers.organizers(id = id, actorId = authentication.userId))

    @PutMapping("/{id}/organizers")
    @Operation(summary = "Replace the co-organizers for a competition")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun updateCompetitionOrganizers(
        authentication: Authentication,
        @PathVariable id: UUID,
        @Valid @RequestBody body: CompetitionOrganizersWrite,
    ) = competitionOrganizers.updateOrganizers(id = id, actorId = authentication.userId, body = body)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
