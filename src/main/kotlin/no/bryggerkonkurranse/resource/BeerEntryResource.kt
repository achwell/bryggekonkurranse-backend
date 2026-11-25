package no.bryggerkonkurranse.resource

import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.EntryFieldOptions
import no.bryggerkonkurranse.model.EntryStyleOption
import no.bryggerkonkurranse.service.BeerEntryService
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
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}/entries", version = AUTH_VERSION)
class BeerEntryResource(private val entries: BeerEntryService) {
    @GetMapping
    fun listBeerEntries(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
    ): ResponseEntity<List<BeerEntryDetails>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(entries.list(competitionId, authentication.userId))

    @GetMapping("/styles")
    fun listEntryStyles(@PathVariable competitionId: UUID, authentication: Authentication): List<EntryStyleOption> =
        entries.listStyles(competitionId, authentication.userId)

    @GetMapping("/styles/{styleId}/fields")
    fun getEntryStyleFields(
        @PathVariable competitionId: UUID,
        @PathVariable styleId: UUID,
        @RequestParam(required = false) entryId: UUID?,
        authentication: Authentication,
    ): EntryFieldOptions = entries.fieldOptions(competitionId, authentication.userId, styleId, entryId)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createBeerEntry(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: BeerEntryWrite,
    ): BeerEntryDetails = entries.create(competitionId, authentication.userId, body)

    @PutMapping("/{entryId}")
    fun updateBeerEntry(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: BeerEntryWrite,
    ): BeerEntryDetails = entries.update(competitionId, authentication.userId, entryId, body)

    @DeleteMapping("/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteBeerEntry(
        @PathVariable competitionId: UUID,
        @PathVariable entryId: UUID,
        authentication: Authentication,
    ) = entries.delete(competitionId, authentication.userId, entryId)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
