package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.StyleCategory
import no.bryggerkonkurranse.entity.StyleFieldDefinition
import no.bryggerkonkurranse.entity.StyleGuideline
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.entity.StyleProfile
import no.bryggerkonkurranse.entity.StyleVitals
import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleEntryField
import no.bryggerkonkurranse.model.StyleGuidelineSummary
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVersionDetails
import no.bryggerkonkurranse.model.StyleVersionSummary
import no.bryggerkonkurranse.model.StyleVitalsData
import java.util.UUID

internal fun StyleGuideline.toSummary(defaultId: UUID?) =
    StyleGuidelineSummary(id = checkNotNull(id), name = name, beverageType = beverageType, isDefault = id == defaultId)

internal fun StyleGuidelineVersion.toSummary(
    defaultId: UUID?,
    originals: Set<UUID>,
) = StyleVersionSummary(id = checkNotNull(id), label = label, isDefault = id == defaultId, hasOriginalSource = id in originals)

internal fun StyleGuidelineVersion.toDetails() =
    StyleVersionDetails(id = checkNotNull(id), label = label, categories = categories.sortedBy { it.number }.map { it.toData() })

private fun StyleCategory.toData() =
    StyleCategoryData(number = number, name = name, styles = styles.sortedBy { it.code }.map { it.toData() })

private fun BeerStyle.toData() =
    BeerStyleData(
        code = code,
        name = name,
        updated = updated,
        updatedNotes = updatedNotes,
        notes = notes,
        vitals = vitals?.toData(),
        profile = profile?.toData(),
        entryFields = entryFields.map { it.toModel() },
    )

internal fun StyleCategoryData.toEntity(version: StyleGuidelineVersion): StyleCategory {
    val category = StyleCategory(version = version, number = number, name = name.trim())
    category.styles.addAll(styles.map { it.toEntity(category) })
    return category
}

internal fun BeerStyleData.toEntity(category: StyleCategory) =
    BeerStyle(
        category = category,
        code = code,
        name = name.trim(),
        updated = updated,
        updatedNotes = updatedNotes,
        notes = notes,
        vitals = vitals?.toEntity(),
        profile = profile?.toEntity(),
    ).apply {
        entryFields.addAll(this@toEntity.entryFields.map { it.toEntity() })
    }

private fun StyleVitalsData.toEntity() =
    StyleVitals(
        ogMin = ogMin,
        ogMax = ogMax,
        fgMin = fgMin,
        fgMax = fgMax,
        abvMin = abvMin,
        abvMax = abvMax,
        ibuMin = ibuMin,
        ibuMax = ibuMax,
        ebcMin = ebcMin,
        ebcMax = ebcMax,
    )

private fun StyleVitals.toData() =
    StyleVitalsData(
        ogMin = ogMin,
        ogMax = ogMax,
        fgMin = fgMin,
        fgMax = fgMax,
        abvMin = abvMin,
        abvMax = abvMax,
        ibuMin = ibuMin,
        ibuMax = ibuMax,
        ebcMin = ebcMin,
        ebcMax = ebcMax,
    )

private fun StyleProfileData.toEntity() =
    StyleProfile(aroma = aroma, look = look, flavor = flavor, mouthfeel = mouthfeel, examples = examples)

internal fun StyleProfile.toData() =
    StyleProfileData(aroma = aroma, look = look, flavor = flavor, mouthfeel = mouthfeel, examples = examples)

internal fun StyleFieldDefinition.toModel() = StyleEntryField(id = id, label = label, type = type, required = required)

private fun StyleEntryField.toEntity() = StyleFieldDefinition(id = id, label = label.trim(), type = type, required = required)
