package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.service.JudgingRoundClosingService
import no.bryggerkonkurranse.service.JudgingRoundDeletionService
import no.bryggerkonkurranse.service.JudgingRoundService
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Judging")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}", version = AUTH_VERSION)
class JudgingRoundResource(
    private val rounds: JudgingRoundService,
    private val roundClosing: JudgingRoundClosingService,
    private val roundDeletion: JudgingRoundDeletionService,
) {
    @PostMapping("/judging/rounds")
    @Operation(summary = "Create a judging round")
    @ResponseStatus(HttpStatus.CREATED)
    fun createJudgingRound(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingRoundWrite,
    ): JudgingRound = rounds.createRound(competitionId, authentication.userId, body)

    @DeleteMapping("/judging/rounds/{roundId}")
    @Operation(summary = "Delete a judging round")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteJudgingRound(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
    ) = roundDeletion.deleteRound(competitionId, authentication.userId, roundId)

    @PostMapping("/judging/rounds/{roundId}/close")
    @Operation(summary = "Close a judging round")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun closeJudgingRound(
        @PathVariable competitionId: UUID,
        @PathVariable roundId: UUID,
        authentication: Authentication,
    ) = roundClosing.closeRound(competitionId, authentication.userId, roundId)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
