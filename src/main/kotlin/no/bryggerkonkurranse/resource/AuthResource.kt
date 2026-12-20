package no.bryggerkonkurranse.resource

import no.bryggerkonkurranse.mapper.toModel
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.Validator
import no.bryggerkonkurranse.configuration.AUTH_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.CsrfResponse
import no.bryggerkonkurranse.model.OrganizationRegistration
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.Profile
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.model.ProfilePicturePreference
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.repository.LocalAccountRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import no.bryggerkonkurranse.service.AccountRegistrationService
import no.bryggerkonkurranse.service.ProfilePictureService
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import io.swagger.v3.oas.annotations.parameters.RequestBody as OpenApiRequestBody

@RestController
@Tag(name = "Authentication and profile")
@RequestMapping(AUTH_API_PATH, version = AUTH_VERSION)
class AuthResource(
    private val accounts: LocalAccountRepository,
    private val users: UserRepository,
    private val registrations: AccountRegistrationService,
    private val validator: Validator,
    private val pictures: ProfilePictureService,
    private val organizations: OrganizationRepository,
) {
    @GetMapping("/csrf")
    @Operation(summary = "Get a CSRF token for session-protected requests")
    fun csrf(
        @Parameter(hidden = true) token: CsrfToken,
    ): CsrfResponse = CsrfResponse(parameterName = token.parameterName, token = token.token, headerName = token.headerName)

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

    @Operation(summary = "Hent profilen til den innloggede brukeren")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    fun profile(authentication: Authentication): Profile {
        val user = currentUser(authentication)
        val fields = user.profile?.toModel() ?: ProfileFields()
        val userId = checkNotNull(user.id)
        val (source, url, customAvailable) = pictures.selection(user)
        val isJudge = user.organizations.any { it.role == OrganizationRole.JUDGE }
        val qualifications = if (isJudge) user.effectiveJudgeQualifications() else emptyList()
        val visibleMemberships = if (user.isMaster()) user.organizations else user.organizations.filter { !it.organization.locked }
        val organizationSummaries =
            visibleMemberships
                .groupBy { it.organization.id }
                .map { [orgId, memberships] ->
                    no.bryggerkonkurranse.model.OrganizationSummary(
                        id = checkNotNull(orgId),
                        name = memberships.first().organization.name,
                        roles = memberships.mapNotNull { it.role }.distinct(),
                        organizationNumber = memberships.first().organization.organizationNumber,
                        logoDataUrl = memberships.first().organization.logoDataUrl,
                    )
                }.toMutableList()
        val hasNonDemoMembership = visibleMemberships.any { it.organization.id != DEMO_ORGANIZATION_ID }
        if (hasNonDemoMembership) {
            organizationSummaries.removeIf { it.id == DEMO_ORGANIZATION_ID }
        }
        if (user.isMaster()) {
            val known = organizationSummaries.mapTo(mutableSetOf()) { it.id }
            val unknownOrganizations =
                organizations.findAll().filter { it.id !in known && !(hasNonDemoMembership && it.id == DEMO_ORGANIZATION_ID) }
            unknownOrganizations.forEach { organization ->
                organizationSummaries.add(
                    no.bryggerkonkurranse.model.OrganizationSummary(
                        id = checkNotNull(organization.id),
                        name = organization.name,
                        roles = emptyList(),
                        organizationNumber = organization.organizationNumber,
                        logoDataUrl = organization.logoDataUrl,
                    ),
                )
            }
        }
        return Profile(
            organizations = organizationSummaries.sortedBy { it.name },
            id = userId,
            name = fields.fullName().ifBlank { user.displayName },
            roles = user.roles.sorted(),
            profileComplete = validator.validate(fields, CompleteProfile::class.java).isEmpty(),
            profile = fields,
            pictureUrl = url,
            pictureSource = source,
            customPictureAvailable = customAvailable,
            judgeQualifications = qualifications,
        )
    }

    @Operation(summary = "Lagre en komplett brukerprofil for den innloggede brukeren")
    @PutMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    fun updateProfile(
        authentication: Authentication,
        @Validated(CompleteProfile::class) @RequestBody fields: ProfileFields,
    ) {
        val user =
            users.lockById(checkNotNull(currentUser(authentication).id))
                ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (user.organizations.any { it.role == OrganizationRole.JUDGE }) {
            fields.judgeQualifications.takeIf { it.isNotEmpty() }?.let { qualifications ->
                registrations.updateJudgeQualifications(user = user, qualifications = qualifications)
            }
        }
        registrations.updateProfile(user = user, fields = fields)
    }

    @Operation(summary = "Vis eller skjul egenopplastet profilbilde")
    @PutMapping("/me/picture/source")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun choosePicture(
        authentication: Authentication,
        @Valid @RequestBody preference: ProfilePicturePreference,
    ) {
        val user = currentUser(authentication)
        pictures.select(userId = checkNotNull(user.id), source = checkNotNull(preference.source))
    }

    @Operation(
        summary = "Last opp et eget profilbilde i PNG- eller JPEG-format",
        requestBody = OpenApiRequestBody(required = true),
    )
    @PostMapping("/me/picture", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun uploadPicture(
        authentication: Authentication,
        @RequestPart("file") file: MultipartFile,
    ) {
        val user = currentUser(authentication)
        pictures.upload(userId = checkNotNull(user.id), file = file)
    }

    @Operation(summary = "Hent eget valgt profilbilde")
    @GetMapping("/me/picture", produces = [MediaType.IMAGE_PNG_VALUE])
    fun customPicture(authentication: Authentication): ResponseEntity<ByteArray> {
        val user = currentUser(authentication)
        val image = pictures.customPicture(user) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .contentType(MediaType.IMAGE_PNG)
            .body(image)
    }

    private fun currentUser(authentication: Authentication): User {
        val principal =
            authentication.principal as? SessionUser
                ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        return accounts.findByUserId(principal.userId)?.user
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
    }
}

private val DEMO_ORGANIZATION_ID = java.util.UUID.fromString("00000000-0000-0000-0000-000000000001")
