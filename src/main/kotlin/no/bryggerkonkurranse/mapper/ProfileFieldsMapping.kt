package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.ProfileFields as StoredProfileFields
import no.bryggerkonkurranse.model.ProfileFields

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
