package no.bryggerkonkurranse.model

data class CsrfResponse(
    val parameterName: String,
    val token: String,
    val headerName: String,
)
