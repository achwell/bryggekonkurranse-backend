package no.bryggerkonkurranse.resource

import no.bryggerkonkurranse.configuration.ADMIN_ORGANIZATIONS_API_PATH
import no.bryggerkonkurranse.configuration.AUTH_VERSION
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.model.LockedWrite
import no.bryggerkonkurranse.model.OrganizationView
import no.bryggerkonkurranse.model.OrganizationWrite
import no.bryggerkonkurranse.repository.OrganizationRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.transaction.annotation.Transactional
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
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@RestController
@RequestMapping(ADMIN_ORGANIZATIONS_API_PATH, version = AUTH_VERSION)
class AdminOrganizationsResource(
    private val organizations: OrganizationRepository,
) {
    @GetMapping
    @Transactional(readOnly = true)
    fun list(): List<OrganizationView> = organizations.findAll(Sort.by("name")).map { it.toView() }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    fun create(
        @Validated @RequestBody body: OrganizationWrite,
    ): OrganizationView {
        try {
            return organizations
                .saveAndFlush(
                    Organization(name = body.name.trim(), organizationNumber = body.organizationNumber, logoDataUrl = body.logoDataUrl),
                ).toView()
        } catch (failure: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Organization name already exists", failure)
        }
    }

    @PutMapping("/{id}")
    @Transactional
    fun update(
        @PathVariable id: UUID,
        @Validated @RequestBody body: OrganizationWrite,
    ): OrganizationView {
        val organization = organizations.findById(id).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        organization.name = body.name.trim()
        organization.organizationNumber = body.organizationNumber
        organization.logoDataUrl = body.logoDataUrl
        try {
            return organizations.saveAndFlush(organization).toView()
        } catch (failure: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Organization name already exists", failure)
        }
    }

    @PutMapping("/{id}/lock")
    @Transactional
    fun setLocked(
        @PathVariable id: UUID,
        @RequestBody body: LockedWrite,
    ): OrganizationView {
        val organization = organizations.findById(id).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        organization.locked = body.locked
        return organization.toView()
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    fun delete(
        @PathVariable id: UUID,
    ) {
        val organization = organizations.findById(id).orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND) }
        try {
            organizations.delete(organization)
            organizations.flush()
        } catch (failure: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Organization is in use", failure)
        }
    }

    private fun Organization.toView() =
        OrganizationView(
            id = checkNotNull(id),
            name = name,
            organizationNumber = organizationNumber,
            logoDataUrl = logoDataUrl,
            locked = locked,
        )
}
