package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.service.BeerEntryCreationService
import no.bryggerkonkurranse.service.BeerEntryDeletionService
import no.bryggerkonkurranse.service.BeerEntryUpdateService
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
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
) {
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
    ): BeerEntryDetails =
        entryUpdates.update(competitionId = competitionId, brewerId = authentication.userId, entryId = entryId, body = body)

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
