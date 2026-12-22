package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.OrganizationSummary

fun Organization.toSummary(roles: List<OrganizationRole> = emptyList()) =
    OrganizationSummary(
        id = checkNotNull(id),
        name = name,
        roles = roles,
        organizationNumber = organizationNumber,
        logoDataUrl = logoDataUrl,
    )
