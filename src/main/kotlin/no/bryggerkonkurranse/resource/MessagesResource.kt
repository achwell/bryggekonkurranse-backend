package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.MESSAGES_API_PATH
import no.bryggerkonkurranse.configuration.Messages
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import tools.jackson.databind.JsonNode

@RestController
@Tag(name = "Messages")
@RequestMapping(MESSAGES_API_PATH, version = AUTH_VERSION)
class MessagesResource(
    private val messages: Messages,
) {
    @GetMapping("/{language}")
    @Operation(summary = "Get the translated message catalog for a language")
    fun catalog(
        @PathVariable language: String,
    ): JsonNode = messages.catalog(language)
}
