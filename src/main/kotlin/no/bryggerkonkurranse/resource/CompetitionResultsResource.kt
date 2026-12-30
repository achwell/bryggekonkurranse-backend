package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.PagedList
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.RankedBeerResult
import no.bryggerkonkurranse.service.PublishedCompetitionResultsPageService
import no.bryggerkonkurranse.service.PublishedCompetitionResultsService
import no.bryggerkonkurranse.service.PublishedCompetitionRoundResultsPageService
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
@Tag(name = "Competition results")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}/results", version = AUTH_VERSION)
class CompetitionResultsResource(
    private val publishedResults: PublishedCompetitionResultsService,
    private val publishedResultPages: PublishedCompetitionResultsPageService,
    private val publishedRoundResultPages: PublishedCompetitionRoundResultsPageService,
) {
    @GetMapping
    @Operation(summary = "Get published competition results")
    fun getCompetitionResults(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @RequestParam(defaultValue = "true") includeResults: Boolean,
    ): ResponseEntity<PublishedCompetitionResults> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(
                publishedResults
                    .getPublished(competitionId = competitionId, actorId = authentication.userId, includeResults = includeResults),
            )

    @GetMapping("/page")
    @Operation(summary = "Get a database page of published competition results")
    fun getCompetitionResultsPage(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(defaultValue = "") search: String,
        @RequestParam(defaultValue = "rank") sort: String,
        @RequestParam(defaultValue = "asc") direction: String,
    ): ResponseEntity<PagedList<RankedBeerResult>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            publishedResultPages.getPublishedPage(competitionId, authentication.userId, page, size, search, sort, direction),
        )

    @GetMapping("/rounds/{roundId}/page")
    @Operation(summary = "Get a database page of published results for one judging round")
    fun getPublishedRoundResultsPage(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(defaultValue = "") search: String,
        @RequestParam(defaultValue = "rank") sort: String,
        @RequestParam(defaultValue = "asc") direction: String,
    ): ResponseEntity<PagedList<RankedBeerResult>> =
        ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
            publishedRoundResultPages
                .getPublishedRoundPage(competitionId, roundId, authentication.userId, page, size, search, sort, direction),
        )

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
