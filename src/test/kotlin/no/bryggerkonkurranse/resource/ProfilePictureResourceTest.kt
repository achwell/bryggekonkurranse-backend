package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.configuration.AUTH_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.ProfilePicturePreference
import no.bryggerkonkurranse.model.ProfilePictureSource
import no.bryggerkonkurranse.service.AuthenticatedUserService
import no.bryggerkonkurranse.service.ProfilePictureService
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestMapping
import java.util.UUID

class ProfilePictureResourceTest {
    @Test
    fun `selected picture is returned as a private png response`() {
        val user = mockk<User>()
        val content = byteArrayOf(1, 2, 3)
        val authenticatedUser =
            mockk<AuthenticatedUserService> {
                every { requireUser(any()) } returns user
            }
        val pictures =
            mockk<ProfilePictureService> {
                every { customPicture(user) } returns content
            }
        val response = ProfilePictureResource(authenticatedUser, pictures).customPicture(authentication())

        assertArrayEquals(content, response.body)
        assertEquals(MediaType.IMAGE_PNG, response.headers.contentType)
        assertEquals("no-store", response.headers.cacheControl)
    }

    @Test
    fun `upload and source selection delegate using the authenticated user id`() {
        val userId = UUID.randomUUID()
        val user = mockk<User> { every { id } returns userId }
        val authentication = authentication(userId)
        val authenticatedUser =
            mockk<AuthenticatedUserService> {
                every { requireUser(authentication) } returns user
            }
        val pictures = mockk<ProfilePictureService>(relaxed = true)
        val resource = ProfilePictureResource(authenticatedUser, pictures)
        val file = MockMultipartFile("file", "picture.png", MediaType.IMAGE_PNG_VALUE, byteArrayOf(5))

        resource.uploadPicture(authentication, file)
        resource.choosePicture(authentication, ProfilePicturePreference(ProfilePictureSource.NONE))

        verify { pictures.upload(userId, file) }
        verify { pictures.select(userId, ProfilePictureSource.NONE) }
    }

    @Test
    fun `picture routes stay under the auth API and keep their methods`() {
        val mapping = ProfilePictureResource::class.java.getAnnotation(RequestMapping::class.java)
        assertEquals(AUTH_API_PATH, mapping.value.single())
        assertEquals(AUTH_VERSION, mapping.version.single().toString())
        assertEquals("/me/picture", route("customPicture"))
        assertEquals("/me/picture", route("uploadPicture"))
        assertEquals("/me/picture/source", route("choosePicture"))
    }

    private fun authentication(userId: UUID = UUID.randomUUID()): Authentication {
        val sessionUser = mockk<SessionUser> { every { this@mockk.userId } returns userId }
        return mockk { every { this@mockk.principal } returns sessionUser }
    }

    private fun route(methodName: String): String {
        val method = ProfilePictureResource::class.java.declaredMethods.single { it.name == methodName }
        return method.getAnnotation(GetMapping::class.java)?.value?.single()
            ?: method.getAnnotation(PostMapping::class.java)?.value?.single()
            ?: method.getAnnotation(PutMapping::class.java)?.value?.single()
            ?: error("Missing route annotation")
    }
}
