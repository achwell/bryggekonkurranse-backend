package no.bryggerkonkurranse.resource

import no.bryggerkonkurranse.configuration.ADMIN_ORGANIZATIONS_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.model.LockedWrite
import no.bryggerkonkurranse.model.OrganizationView
import no.bryggerkonkurranse.model.OrganizationWrite
import no.bryggerkonkurranse.service.AdminOrganizationService
import org.springframework.http.HttpStatus
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping(ADMIN_ORGANIZATIONS_API_PATH, version = AUTH_VERSION)
class AdminOrganizationsResource(
    private val organizations: AdminOrganizationService,
) {
    @GetMapping
    fun list(): List<OrganizationView> = organizations.list()

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @Validated @RequestBody body: OrganizationWrite,
    ): OrganizationView = organizations.create(body)

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: UUID,
        @Validated @RequestBody body: OrganizationWrite,
    ): OrganizationView = organizations.update(id, body)

    @PutMapping("/{id}/lock")
    fun setLocked(
        @PathVariable id: UUID,
        @RequestBody body: LockedWrite,
    ): OrganizationView = organizations.setLocked(id, body)

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @PathVariable id: UUID,
    ) = organizations.delete(id)
}
