package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.mapper.toAdminOrganizationView
import no.bryggerkonkurranse.model.LockedWrite
import no.bryggerkonkurranse.model.OrganizationView
import no.bryggerkonkurranse.model.OrganizationWrite
import no.bryggerkonkurranse.repository.OrganizationRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
@Transactional(readOnly = true)
class AdminOrganizationService(
    private val organizations: OrganizationRepository,
) {
    fun list(): List<OrganizationView> = organizations.findAll(Sort.by("name")).map { it.toAdminOrganizationView() }

    @Transactional
    fun create(body: OrganizationWrite): OrganizationView =
        saveAndMap(
            Organization(name = body.name.trim(), organizationNumber = body.organizationNumber, logoDataUrl = body.logoDataUrl),
        )

    @Transactional
    fun update(
        id: UUID,
        body: OrganizationWrite,
    ): OrganizationView {
        val organization = findOrganization(id)
        organization.name = body.name.trim()
        organization.organizationNumber = body.organizationNumber
        organization.logoDataUrl = body.logoDataUrl
        return saveAndMap(organization)
    }

    @Transactional
    fun setLocked(
        id: UUID,
        body: LockedWrite,
    ): OrganizationView = findOrganization(id).apply { locked = body.locked }.toAdminOrganizationView()

    @Transactional
    fun delete(id: UUID) {
        val organization = findOrganization(id)
        try {
            organizations.delete(organization)
            organizations.flush()
        } catch (failure: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Organization is in use", failure)
        }
    }

    private fun saveAndMap(organization: Organization): OrganizationView =
        try {
            organizations.saveAndFlush(organization).toAdminOrganizationView()
        } catch (failure: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Organization name already exists", failure)
        }

    private fun findOrganization(id: UUID): Organization = organizations.findById(id).orElseThrow { notFound() }

    private fun notFound() = ResponseStatusException(HttpStatus.NOT_FOUND)
}
