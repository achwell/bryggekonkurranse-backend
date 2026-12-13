package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.model.PasswordResetConfirmation
import no.bryggerkonkurranse.model.PasswordResetRequest
import no.bryggerkonkurranse.service.PasswordResetMailer
import no.bryggerkonkurranse.service.PasswordResetService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.Locale

@RestController
@RequestMapping("$AUTH_API_PATH/password-reset", version = AUTH_VERSION)
class PasswordResetResource(
    private val reset: PasswordResetService,
    private val mailer: PasswordResetMailer,
) {
    @PostMapping("/request")
    @Operation(summary = "Request a password reset email")
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun requestPasswordReset(
        @Valid @RequestBody body: PasswordResetRequest,
        locale: Locale,
    ) {
        mailer.requireConfigured()
        reset.request(address = body.email, locale = locale)
    }

    @PostMapping("/confirm")
    @Operation(summary = "Set a new password using a reset token")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun confirmPasswordReset(
        @Valid @RequestBody body: PasswordResetConfirmation,
    ) {
        reset.confirm(body)
    }
}
