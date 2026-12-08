package no.bryggerkonkurranse.model

import io.swagger.v3.oas.annotations.media.Schema

@Schema(enumAsRef = true)
enum class JudgeQualification { NORBRYGG, BJCP, SHBF, OTHER, NOT_CERTIFIED }
