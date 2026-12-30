package no.bryggerkonkurranse.resource

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.model.OrganizationRegistration
import no.bryggerkonkurranse.model.Registration
import no.bryggerkonkurranse.service.AccountRegistrationService
import org.junit.jupiter.api.Test

class AccountRegistrationResourceTest {
    @Test
    fun `forwards local account registration`() {
        val registration = mockk<Registration>()
        val registrations =
            mockk<AccountRegistrationService> {
                every { create(registration) } returns mockk()
            }

        AccountRegistrationResource(registrations).register(registration)

        verify(exactly = 1) { registrations.create(registration) }
    }

    @Test
    fun `forwards organization registration`() {
        val registration = mockk<OrganizationRegistration>()
        val registrations =
            mockk<AccountRegistrationService> {
                every { createOrganization(registration) } returns Unit
            }

        AccountRegistrationResource(registrations).registerOrganization(registration)

        verify(exactly = 1) { registrations.createOrganization(registration) }
    }
}
