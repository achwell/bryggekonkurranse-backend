package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable

@Embeddable
data class ProfileFields(
    @field:Column(length = 100)
    val firstName: String? = null,

    @field:Column(length = 100)
    val middleName: String? = null,

    @field:Column(length = 100)
    val lastName: String? = null,

    @field:Column(length = 255)
    val address: String? = null,

    @field:Column(length = 20)
    val zip: String? = null,

    @field:Column(length = 100)
    val city: String? = null,

    @field:Column(length = 32)
    val phone: String? = null,

    @field:Column(length = 254, unique = true)
    val email: String? = null,

    @field:Column(length = 160)
    val breweryName: String? = null,
)
