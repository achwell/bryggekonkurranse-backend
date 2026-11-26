package no.bryggerkonkurranse.resource

import no.bryggerkonkurranse.configuration.backendText
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import jakarta.validation.Valid
import jakarta.validation.Validator
import no.bryggerkonkurranse.configuration.AUTH_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompleteProfile
import no.bryggerkonkurranse.model.CsrfResponse
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.Profile
import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.model.ProfilePicturePreference
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.LocalAccountRepository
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
@RequestMapping(AUTH_API_PATH, version = AUTH_VERSION)
class AuthResource(
    private val accounts: LocalAccountRepository,
    private val users: UserRepository,
    private val registrations: AccountRegistrationService,
    private val validator: Validator,
    private val pictures: ProfilePictureService,
) {
    @GetMapping("/csrf")
    fun csrf(@Parameter(hidden = true) token: CsrfToken): CsrfResponse =
        CsrfResponse(token.parameterName, token.token, token.headerName)

    @Operation(summary = "Opprett lokal konto med komplett brukerprofil")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Validated(CompleteProfile::class) @RequestBody registration: Registration) {
        registrations.create(registration)
    }

    @Operation(summary = "Hent profilen til den innloggede brukeren")
    @GetMapping("/me")
    @Transactional(readOnly = true)
    fun profile(authentication: Authentication): Profile {
        val user = currentUser(authentication)
        val fields = user.profile?.toModel() ?: ProfileFields()
        val userId = checkNotNull(user.id)
        val picture = pictures.selection(user)
        val isJudge = Role.JUDGE in user.roles
        val qualifications = if (isJudge) user.effectiveJudgeQualifications() else emptyList()
        return Profile(
            userId,
            fields.fullName().ifBlank { user.displayName },
            user.roles.sorted(),
            validator.validate(fields, CompleteProfile::class.java).isEmpty(),
            fields,
            picture.url,
            picture.source,
            picture.customAvailable,
            qualifications,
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
        val user = users.lockById(checkNotNull(currentUser(authentication).id))
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        if (Role.JUDGE in user.roles) {
            fields.judgeQualifications?.let { qualifications ->
                if (qualifications.isEmpty() || qualifications.any { it == null } || qualifications.distinct().size != qualifications.size) {
                    throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendQualificationRequired"))
                }
                if (JudgeQualification.NOT_CERTIFIED in qualifications && qualifications.size > 1) {
                    throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendQualificationExclusive"))
                }
                val selected = qualifications.filterNotNull().toSet()
                user.judgeQualifications.retainAll(selected)
                user.judgeQualifications.addAll(selected)
            }
        }
        registrations.updateProfile(user, fields)
    }

    @Operation(summary = "Vis eller skjul egenopplastet profilbilde")
    @PutMapping("/me/picture/source")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun choosePicture(
        authentication: Authentication,
        @Valid @RequestBody preference: ProfilePicturePreference,
    ) {
        val user = currentUser(authentication)
        pictures.select(checkNotNull(user.id), checkNotNull(preference.source))
    }

    @Operation(
        summary = "Last opp et eget profilbilde i PNG- eller JPEG-format",
        requestBody = OpenApiRequestBody(required = true),
    )
    @PostMapping("/me/picture", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun uploadPicture(authentication: Authentication, @RequestPart("file") file: MultipartFile) {
        val user = currentUser(authentication)
        pictures.upload(checkNotNull(user.id), file)
    }

    @Operation(summary = "Hent eget valgt profilbilde")
    @GetMapping("/me/picture", produces = [MediaType.IMAGE_PNG_VALUE])
    fun customPicture(authentication: Authentication): ResponseEntity<ByteArray> {
        val user = currentUser(authentication)
        val image = pictures.customPicture(user) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .contentType(MediaType.IMAGE_PNG)
            .body(image)
    }

    private fun currentUser(authentication: Authentication): User {
        val principal = authentication.principal as? SessionUser
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
        return accounts.findByUserId(principal.userId)?.user
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
    }
}
