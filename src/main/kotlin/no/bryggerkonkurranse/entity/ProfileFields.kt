package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class ProfileFields(
    @field:Column(length = 100)
    var firstName: String? = null,
    @field:Column(length = 100)
    var middleName: String? = null,
    @field:Column(length = 100)
    var lastName: String? = null,
    @field:Column(length = 255)
    var address: String? = null,
    @field:Column(length = 20)
    var zip: String? = null,
    @field:Column(length = 100)
    var city: String? = null,
    @field:Column(length = 32)
    var phone: String? = null,
    @field:Column(length = 254)
    var email: String? = null,
    @field:Column(length = 160)
    var breweryName: String? = null,
)
