package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.AUTH_V1_PATH
import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.ProfilePictureSource
import no.bryggerkonkurranse.repository.ProfilePictureRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

data class PictureSelection(
    val source: ProfilePictureSource,
    val url: String?,
    val customAvailable: Boolean,
)

@Service
class ProfilePictureService(
    private val users: UserRepository,
    private val pictures: ProfilePictureRepository,
) {
    fun selection(user: User): PictureSelection {
        val revision = pictures.revision(checkNotNull(user.id))
        val source =
            when (user.profilePictureSource) {
                ProfilePictureSource.CUSTOM -> if (revision != null) ProfilePictureSource.CUSTOM else ProfilePictureSource.NONE
                ProfilePictureSource.NONE -> ProfilePictureSource.NONE
            }
        val url =
            when (source) {
                ProfilePictureSource.CUSTOM -> "$AUTH_V1_PATH/me/picture?v=$revision"
                ProfilePictureSource.NONE -> null
            }
        return PictureSelection(source = source, url = url, customAvailable = revision != null)
    }

    fun customPicture(user: User): ByteArray? =
        if (user.profilePictureSource == ProfilePictureSource.CUSTOM) pictures.content(checkNotNull(user.id)) else null

    @Transactional
    fun upload(
        userId: UUID,
        file: MultipartFile,
    ) {
        val bitmap = normalizeProfilePicture(file)
        val user = lockUser(userId)
        pictures.save(userId, bitmap)
        user.profilePictureSource = ProfilePictureSource.CUSTOM
    }

    @Transactional
    fun select(
        userId: UUID,
        source: ProfilePictureSource,
    ) {
        val user = lockUser(userId)
        if (source == ProfilePictureSource.CUSTOM && pictures.revision(userId) == null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendUploadPictureFirst"))
        }
        user.profilePictureSource = source
    }

    private fun lockUser(id: UUID): User = users.lockById(id) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)
}
