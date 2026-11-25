package no.bryggerkonkurranse.resource

import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.CompetitionOrganizers
import no.bryggerkonkurranse.model.CompetitionOrganizersWrite
import no.bryggerkonkurranse.service.CompetitionService
import org.springframework.http.HttpStatus
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping(COMPETITIONS_API_PATH, version = AUTH_VERSION)
class CompetitionResource(private val competitions: CompetitionService) {
    @GetMapping
    fun listCompetitions(authentication: Authentication): ResponseEntity<List<CompetitionDetails>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(competitions.list(authentication.userId))

    @GetMapping("/{id}")
    fun getCompetition(@PathVariable id: UUID, authentication: Authentication): ResponseEntity<CompetitionDetails> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(competitions.get(id, authentication.userId))

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createCompetition(
        authentication: Authentication,
        @Valid @RequestBody body: CompetitionWrite,
    ): CompetitionDetails = competitions.create(authentication.userId, body)

    @PutMapping("/{id}")
    fun updateCompetition(
        authentication: Authentication,
        @PathVariable id: UUID,
        @Valid @RequestBody body: CompetitionWrite,
    ): CompetitionDetails = competitions.update(id, authentication.userId, body)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteCompetition(authentication: Authentication, @PathVariable id: UUID) =
        competitions.delete(id, authentication.userId)

    @GetMapping("/{id}/organizers")
    fun getCompetitionOrganizers(authentication: Authentication, @PathVariable id: UUID): ResponseEntity<CompetitionOrganizers> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(competitions.organizers(id, authentication.userId))

    @PutMapping("/{id}/organizers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun updateCompetitionOrganizers(
        authentication: Authentication,
        @PathVariable id: UUID,
        @Valid @RequestBody body: CompetitionOrganizersWrite,
    ) = competitions.updateOrganizers(id, authentication.userId, body)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
