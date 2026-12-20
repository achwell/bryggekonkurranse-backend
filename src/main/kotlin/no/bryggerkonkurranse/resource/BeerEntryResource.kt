package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.EntryFieldOptions
import no.bryggerkonkurranse.model.EntryStyleOption
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.service.ListPageQuery
import no.bryggerkonkurranse.service.BeerEntryCreationService
import no.bryggerkonkurranse.service.BeerEntryDeletionService
import no.bryggerkonkurranse.service.BeerEntryUpdateService
import no.bryggerkonkurranse.service.BeerEntryQueryService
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
@Tag(name = "Beer entries")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}/entries", version = AUTH_VERSION)
class BeerEntryResource(
    private val entryCreation: BeerEntryCreationService,
    private val entryDeletion: BeerEntryDeletionService,
    private val entryUpdates: BeerEntryUpdateService,
    private val queries: BeerEntryQueryService,
) {
    @GetMapping
    @Operation(summary = "List beer entries in a competition")
    fun listBeerEntries(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): ResponseEntity<List<BeerEntryDetails>> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(queries.list(competitionId = competitionId, brewerId = authentication.userId))

    @GetMapping("/page")
    @Operation(summary = "List a page of beer entries in a competition")
    fun listBeerEntriesPage(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(defaultValue = "name") sort: String,
        @RequestParam(defaultValue = "asc") direction: String,
        @RequestParam(defaultValue = "") search: String,
    ): ResponseEntity<PagedList<BeerEntryDetails>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            queries.listPage(
                competitionId = competitionId,
                brewerId = authentication.userId,
                query = ListPageQuery(page, size, sort, direction, search),
            ),
        )

    @GetMapping("/styles")
    @Operation(summary = "List styles available for competition entries")
    fun listEntryStyles(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): List<EntryStyleOption> = queries.listStyles(competitionId = competitionId, brewerId = authentication.userId)

    @GetMapping("/styles/{styleId}/fields")
    @Operation(summary = "Get custom entry fields for a style")
    fun getEntryStyleFields(
        @PathVariable competitionId: UUID,
        @PathVariable styleId: UUID,
        @RequestParam(required = false) entryId: UUID?,
        authentication: Authentication,
    ): EntryFieldOptions =
        queries.fieldOptions(
            competitionId = competitionId,
            brewerId = authentication.userId,
            styleId = styleId,
            entryId = entryId,
        )

    @PostMapping
    @Operation(summary = "Create a beer entry")
    @ResponseStatus(HttpStatus.CREATED)
    fun createBeerEntry(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: BeerEntryWrite,
    ): BeerEntryDetails = entryCreation.create(competitionId = competitionId, brewerId = authentication.userId, body = body)

    @PutMapping("/{entryId}")
    @Operation(summary = "Update a beer entry")
    fun updateBeerEntry(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: BeerEntryWrite,
    ): BeerEntryDetails = entryUpdates.update(competitionId = competitionId, brewerId = authentication.userId, entryId = entryId, body = body)

    @DeleteMapping("/{entryId}")
    @Operation(summary = "Delete a beer entry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteBeerEntry(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
    ) = entryDeletion.delete(competitionId = competitionId, brewerId = authentication.userId, entryId = entryId)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
