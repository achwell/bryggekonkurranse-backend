package no.bryggerkonkurranse.resource

import no.bryggerkonkurranse.model.ProfileFields
import no.bryggerkonkurranse.entity.ProfileFields as StoredProfileFields

internal fun StoredProfileFields.toModel() =
    ProfileFields(
        firstName = firstName,
        middleName = middleName,
        lastName = lastName,
        address = address,
        zip = zip,
        city = city,
        phone = phone,
        email = email,
        breweryName = breweryName,
    )

internal fun ProfileFields.toEntity() =
    StoredProfileFields(
        firstName = firstName,
        middleName = middleName,
        lastName = lastName,
        address = address,
        zip = zip,
        city = city,
        phone = phone,
        email = email,
        breweryName = breweryName,
    )
