package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.model.OrganizationWrite
import no.bryggerkonkurranse.repository.OrganizationRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Optional
import java.util.UUID

class AdminOrganizationServiceTest {
    @Test
    fun `trims organization name before saving and maps the result`() {
        val id = UUID.randomUUID()
        val saved = organization(id = id, name = "Example")
        val input = slot<Organization>()
        val repository =
            mockk<OrganizationRepository> {
                every { saveAndFlush(capture(input)) } returns saved
            }
        val service = AdminOrganizationService(repository)

        (val id1 = id, val name) = service.create(OrganizationWrite(" Example ", "123456789", "logo"))

        assertEquals("Example", input.captured.name)
        assertEquals("123456789", input.captured.organizationNumber)
        assertEquals("logo", input.captured.logoDataUrl)
        assertEquals(id, id1)
        assertEquals("Example", name)
    }

    @Test
    fun `converts duplicate organization data into conflict`() {
        val repository =
            mockk<OrganizationRepository> {
                every { saveAndFlush(any<Organization>()) } throws DataIntegrityViolationException("duplicate")
            }
        val service = AdminOrganizationService(repository)

        val exception =
            assertThrows(ResponseStatusException::class.java) {
                service.create(OrganizationWrite("Example", "123456789"))
            }

        assertEquals(HttpStatus.CONFLICT, HttpStatus.valueOf(exception.statusCode.value()))
    }

    @Test
    fun `converts deletion constraint into conflict`() {
        val id = UUID.randomUUID()
        val organization = organization(id = id, name = "Used")
        val repository =
            mockk<OrganizationRepository> {
                every { findById(id) } returns Optional.of(organization)
                every { delete(organization) } throws DataIntegrityViolationException("in use")
            }
        val service = AdminOrganizationService(repository)

        val exception = assertThrows(ResponseStatusException::class.java) { service.delete(id) }

        assertEquals(HttpStatus.CONFLICT, HttpStatus.valueOf(exception.statusCode.value()))
        verify(exactly = 0) { repository.flush() }
    }

    private fun organization(
        id: UUID,
        name: String,
    ): Organization =
        mockk {
            every { this@mockk.id } returns id
            every { this@mockk.name } returns name
            every { organizationNumber } returns "123456789"
            every { logoDataUrl } returns "logo"
            every { locked } returns false
        }
}
