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

internal fun StyleGuideline.toSummary(defaultId: UUID?) = StyleGuidelineSummary(checkNotNull(id), name, beverageType, id == defaultId)

internal fun StyleGuidelineVersion.toSummary(defaultId: UUID?, originals: Set<UUID>) =
    StyleVersionSummary(checkNotNull(id), label, id == defaultId, id in originals)

internal fun StyleGuidelineVersion.toDetails() =
    StyleVersionDetails(checkNotNull(id), label, categories.sortedBy { it.number }.map { it.toData() })

private fun StyleCategory.toData() =
    StyleCategoryData(number, name, styles.sortedBy { it.code }.map { it.toData() })

private fun BeerStyle.toData() =
    BeerStyleData(code, name, updated, updatedNotes, notes, vitals?.toData(), profile?.toData(), entryFields.map { it.toModel() })

internal fun StyleCategoryData.toEntity(version: StyleGuidelineVersion): StyleCategory {
    val category = StyleCategory(version, number, name.trim())
    category.styles.addAll(styles.filterNotNull().map { it.toEntity(category) })
    return category
}

internal fun BeerStyleData.toEntity(category: StyleCategory) =
    BeerStyle(category, code, name.trim(), updated, updatedNotes, notes, vitals?.toEntity(), profile?.toEntity()).apply {
        entryFields.addAll(this@toEntity.entryFields.filterNotNull().map { it.toEntity() })
    }

private fun StyleVitalsData.toEntity() =
    StyleVitals(ogMin, ogMax, fgMin, fgMax, abvMin, abvMax, ibuMin, ibuMax, ebcMin, ebcMax)

private fun StyleVitals.toData() =
    StyleVitalsData(ogMin, ogMax, fgMin, fgMax, abvMin, abvMax, ibuMin, ibuMax, ebcMin, ebcMax)

private fun StyleProfileData.toEntity() = StyleProfile(aroma, look, flavor, mouthfeel, examples)

internal fun StyleProfile.toData() = StyleProfileData(aroma, look, flavor, mouthfeel, examples)


internal fun StyleFieldDefinition.toModel() = StyleEntryField(id, label, type, required)

private fun StyleEntryField.toEntity() = StyleFieldDefinition(id, label.trim(), type, required)
