package no.bryggerkonkurranse.resource

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.parameters.RequestBody as OpenApiRequestBody
import jakarta.validation.Valid
import no.bryggerkonkurranse.configuration.AUTH_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.model.ProfilePicturePreference
import no.bryggerkonkurranse.service.AuthenticatedUserService
import no.bryggerkonkurranse.service.ProfilePictureService
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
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

@RestController
@RequestMapping(AUTH_API_PATH, version = AUTH_VERSION)
class ProfilePictureResource(
    private val authenticatedUser: AuthenticatedUserService,
    private val pictures: ProfilePictureService,
) {
    @Operation(summary = "Vis eller skjul egenopplastet profilbilde")
    @PutMapping("/me/picture/source")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun choosePicture(
        authentication: Authentication,
        @Valid @RequestBody preference: ProfilePicturePreference,
    ) {
        val userId = checkNotNull(authenticatedUser.requireUser(authentication).id)
        pictures.select(userId = userId, source = checkNotNull(preference.source))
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
        val userId = checkNotNull(authenticatedUser.requireUser(authentication).id)
        pictures.upload(userId = userId, file = file)
    }

    @Operation(summary = "Hent eget valgt profilbilde")
    @GetMapping("/me/picture", produces = [MediaType.IMAGE_PNG_VALUE])
    fun customPicture(authentication: Authentication): ResponseEntity<ByteArray> {
        val user = authenticatedUser.requireUser(authentication)
        val image = pictures.customPicture(user) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .contentType(MediaType.IMAGE_PNG)
            .body(image)
    }
}
