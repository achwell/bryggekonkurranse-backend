package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.model.OrganizationView

fun Organization.toAdminOrganizationView() =
    OrganizationView(
        id = checkNotNull(id),
        name = name,
        organizationNumber = organizationNumber,
        logoDataUrl = logoDataUrl,
        locked = locked,
    )
