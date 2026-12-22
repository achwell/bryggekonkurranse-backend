package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.COMPETITIONS_API_PATH
import no.bryggerkonkurranse.util.userId
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingPanelWrite
import no.bryggerkonkurranse.service.JudgingPanelService
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@Tag(name = "Judging")
@RequestMapping("$COMPETITIONS_API_PATH/{competitionId}", version = AUTH_VERSION)
class JudgingPanelResource(
    private val panels: JudgingPanelService,
) {
    @PostMapping("/judging/panels")
    @Operation(summary = "Create a judging panel")
    @ResponseStatus(HttpStatus.CREATED)
    fun createJudgingPanel(
        @PathVariable competitionId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingPanelWrite,
    ): JudgingPanel = panels.createPanel(competitionId, authentication.userId, body)

    @PutMapping("/judging/panels/{panelId}")
    @Operation(summary = "Update a judging panel")
    fun updateJudgingPanelDetails(
        @PathVariable competitionId: UUID,
        @PathVariable panelId: UUID,
        authentication: Authentication,
        @Valid @RequestBody body: JudgingPanelWrite,
    ): JudgingPanel = panels.updatePanel(competitionId, authentication.userId, panelId, body)

    @DeleteMapping("/judging/panels/{panelId}")
    @Operation(summary = "Delete a judging panel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteJudgingPanel(
        @PathVariable competitionId: UUID,
        @PathVariable panelId: UUID,
        authentication: Authentication,
    ) = panels.deletePanel(competitionId, authentication.userId, panelId)

}
