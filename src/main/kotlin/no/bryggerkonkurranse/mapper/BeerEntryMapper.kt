package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.BeerEntry
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import no.bryggerkonkurranse.model.BaseStyleChoice
import no.bryggerkonkurranse.model.BeerEntryDetails
import no.bryggerkonkurranse.model.BeerEntryStyle
import no.bryggerkonkurranse.model.EntryFieldValue

private val bjcpProductCode = Regex("[MC]\\d+[A-Z]")

fun BeerEntry.toDetails() =
    BeerEntryDetails(
        id = checkNotNull(id),
        name = name,
        description = description,
        style = style.toModel(),
        beverageType = beverageType,
        abv = measurements?.abv,
        ibu = measurements?.ibu,
        ebc = measurements?.ebc,
        brewDate = measurements?.brewDate,
        productionDate = measurements?.productionDate,
        sweetness = measurements?.sweetness,
        carbonation = measurements?.carbonation,
        customFields = submittedFields(),
        disqualificationComment = disqualificationComment,
    )

fun RegisteredBeerStyle.toModel() =
    BeerEntryStyle(
        styleId = styleId,
        versionId = versionId,
        guidelineName = guidelineName,
        versionLabel = versionLabel,
        categoryNumber = categoryNumber,
        categoryName = categoryName,
        code = code,
        name = name,
    )

fun BeerEntry.submittedFields(): List<EntryFieldValue> {
    val values = fieldValues.associateBy { it.fieldId }
    return catalogStyle.entryFields.mapNotNull { field ->
        (val value, val base = baseStyle) = values[field.id] ?: return@mapNotNull null
        EntryFieldValue(
            field = field.toModel(),
            value = base?.id?.toString() ?: value,
            displayValue =
                base?.let {
                    BaseStyleChoice(
                        id = checkNotNull(it.id),
                        categoryNumber = it.category.number,
                        code = it.code,
                        name = it.name,
                        versionLabel = it.category.version.label,
                    ).displayLabel()
                },
        )
    }
}

fun styleCode(
    categoryNumber: Int,
    code: String,
): String = if (code.matches(bjcpProductCode)) code else "$categoryNumber$code"

internal fun BaseStyleChoice.displayLabel(): String = "${styleCode(categoryNumber, code)} · $name ($versionLabel)"
