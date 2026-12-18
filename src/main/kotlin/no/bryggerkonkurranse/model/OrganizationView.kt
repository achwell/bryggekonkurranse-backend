package no.bryggerkonkurranse.model

data class OrganizationView(
    val id: java.util.UUID,
    val name: String,
    val organizationNumber: String,
    val logoDataUrl: String?,
    val locked: Boolean,
)
