package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

@Schema(name = "OrganizationRole", enumAsRef = true)
enum class OrganizationRole { ADMIN, ORGANIZER, JUDGE }
