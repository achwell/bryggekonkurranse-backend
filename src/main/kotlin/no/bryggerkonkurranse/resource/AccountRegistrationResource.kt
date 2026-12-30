package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import no.bryggerkonkurranse.configuration.AUTH_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.OrganizationRegistration
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.service.AccountRegistrationService
import org.springframework.http.HttpStatus
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "Account registration")
@RequestMapping(AUTH_API_PATH, version = AUTH_VERSION)
class AccountRegistrationResource(
    private val registrations: AccountRegistrationService,
) {
    @Operation(summary = "Opprett lokal konto med komplett brukerprofil")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(
        @Validated(CompleteProfile::class) @RequestBody registration: Registration,
    ) {
        registrations.create(registration)
    }

    @Operation(summary = "Opprett organisasjon og administrator-konto")
    @PostMapping("/register-organization")
    @ResponseStatus(HttpStatus.CREATED)
    fun registerOrganization(
        @Validated(CompleteProfile::class) @RequestBody registration: OrganizationRegistration,
    ) {
        registrations.createOrganization(registration)
    }
}
