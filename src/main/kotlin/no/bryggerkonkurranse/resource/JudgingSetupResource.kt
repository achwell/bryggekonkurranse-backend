package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.model.JudgingSite
import no.bryggerkonkurranse.model.JudgingSiteWrite
import no.bryggerkonkurranse.service.JudgingSiteService
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Judging")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}", version = AUTH_VERSION)
class JudgingSetupResource(
    private val sites: JudgingSiteService,
) {
    @PutMapping("/judging/sites/{siteId}")
    @Operation(summary = "Update a judging site")
    fun updateJudgingSite(
        @PathVariable competitionId: UUID,
        @PathVariable siteId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingSiteWrite,
    ): JudgingSite = sites.updateSite(competitionId, authentication.userId, siteId, body)

    private val Authentication.userId: UUID
        get() = (principal as SessionUser).userId
}
