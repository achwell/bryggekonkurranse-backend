package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportConflict
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.model.StyleVitalsData

internal data class MergedStyleImport(
    val version: StyleVersionWrite,
    val conflicts: List<StyleImportConflict>,
)

private fun categoryKey(
    category: StyleCategoryData,
    positionalCodes: Boolean,
) = if (positionalCodes) category.name.filterNot(Char::isWhitespace) else category.number.toString()

private fun styleKey(
    style: BeerStyleData,
    positionalCodes: Boolean,
) = if (positionalCodes) style.name.filterNot(Char::isWhitespace) else style.code

internal fun hasMatchingStyle(
    current: List<StyleCategoryData>,
    source: StyleVersionWrite,
    positionalCodes: Boolean,
): Boolean {
    val sourceCategories = source.categories.groupBy { categoryKey(it, positionalCodes) }
    return current.any { category ->
        val match = sourceCategories[categoryKey(category, positionalCodes)]?.singleOrNull() ?: return@any false
        val sourceKeys = match.styles.groupingBy { styleKey(it, positionalCodes) }.eachCount()
        category.styles.any { sourceKeys[styleKey(it, positionalCodes)] == 1 }
    }
}

internal fun mergeStyleImport(
    incoming: StyleVersionWrite,
    previous: List<StyleCategoryData>,
    source: StyleVersionWrite?,
    positionalCodes: Boolean,
    choices: Map<String, StyleImportChoice> = emptyMap(),
    importSource: StyleVersionWrite? = null,
): MergedStyleImport {
    val categoryKey = { category: StyleCategoryData -> categoryKey(category, positionalCodes) }
    val styleKey = { style: BeerStyleData -> styleKey(style, positionalCodes) }

    // The bundled BJCP versions were seeded with an earlier numbering scheme.
    val legacyCategoryKey = { category: StyleCategoryData ->
        if (importSource != null && category.number == 35 && category.name == "APPENDIX B: LOCAL STYLES") {
            "99"
        } else {
            categoryKey(category)
        }
    }
    val previousCategories = previous.groupBy(legacyCategoryKey)
    val sourceCategories = source?.categories.orEmpty().groupBy(legacyCategoryKey)
    val importSourceCategories = importSource?.categories.orEmpty().groupBy(categoryKey)
    val incomingCategories = incoming.categories.groupingBy(categoryKey).eachCount()
    val conflicts = mutableListOf<StyleImportConflict>()

    val categories =
        incoming.categories.map { category ->
            val key = categoryKey(category)
            val oldCategory = previousCategories[key]?.singleOrNull() ?: return@map category
            if (incomingCategories[key] != 1) return@map category
            val originalImportStyles =
                importSourceCategories[key]
                    ?.singleOrNull()
                    ?.styles
                    .orEmpty()
                    .groupBy(styleKey)
            val legacyCodePrefix = Regex("[MC]${category.number}([A-Z])")
            val legacyStyleKey = { style: BeerStyleData ->
                if (importSource != null && !positionalCodes) {
                    legacyCodePrefix
                        .matchEntire(style.code)
                        ?.groupValues
                        ?.get(1)
                        ?.takeIf { originalImportStyles[it]?.singleOrNull()?.name == style.name } ?: styleKey(style)
                } else {
                    styleKey(style)
                }
            }
            val oldStyles = oldCategory.styles.groupBy(legacyStyleKey)
            val oldSourceStyles =
                sourceCategories[key]
                    ?.singleOrNull()
                    ?.styles
                    .orEmpty()
                    .groupBy(legacyStyleKey)
            val requestedKeys = category.styles.groupingBy(styleKey).eachCount()
            category.copy(
                styles =
                    category.styles.map styleMap@{ style ->
                        val styleKey = styleKey(style)
                        val previousStyle = oldStyles[styleKey]?.singleOrNull() ?: return@styleMap style
                        if (requestedKeys[styleKey] != 1) return@styleMap style
                        val inherited = style.copy(entryFields = previousStyle.entryFields.ifEmpty { style.entryFields })
                        val originalStyle = oldSourceStyles[styleKey]?.singleOrNull() ?: return@styleMap inherited
                        val originalImportStyle = originalImportStyles[styleKey]?.singleOrNull() ?: originalStyle
                        mergeStyle(inherited, previousStyle, originalStyle, originalImportStyle, category.number, conflicts, choices)
                    },
            )
        }
    return MergedStyleImport(incoming.copy(categories = categories), conflicts)
}

private fun mergeStyle(
    incoming: BeerStyleData,
    previous: BeerStyleData,
    original: BeerStyleData,
    originalImport: BeerStyleData,
    category: Int,
    conflicts: MutableList<StyleImportConflict>,
    choices: Map<String, StyleImportChoice>,
): BeerStyleData {
    fun <T> conflict(
        field: String,
        source: T,
        local: T,
        fresh: T,
        display: (T) -> String?,
    ): T {
        val key = "$category:${incoming.code}:$field"
        conflicts +=
            StyleImportConflict(
                key,
                category,
                incoming.code,
                incoming.name,
                field,
                display(source),
                display(local),
                display(fresh),
            )
        return if (choices[key] == StyleImportChoice.LOCAL) local else fresh
    }

    fun choose(
        field: String,
        stored: String?,
        parsed: String?,
        local: String?,
        fresh: String?,
    ): String? {
        if (equivalent(local, stored)) return fresh
        if (equivalent(local, fresh) || equivalent(fresh, parsed)) return local
        return conflict(field, parsed, local, fresh) { it }
    }

    fun range(
        field: String,
        stored: Pair<Double?, Double?>,
        parsed: Pair<Double?, Double?>,
        local: Pair<Double?, Double?>,
        fresh: Pair<Double?, Double?>,
    ): Pair<Double?, Double?> {
        val overlap =
            (local.first != stored.first && fresh.first != parsed.first && local.first != fresh.first) ||
                (local.second != stored.second && fresh.second != parsed.second && local.second != fresh.second)
        val minimum = if (local.first != stored.first) local.first else fresh.first
        val maximum = if (local.second != stored.second) local.second else fresh.second
        if (!overlap && (minimum == null || maximum == null || minimum <= maximum)) return minimum to maximum
        return conflict(field, parsed, local, fresh) { (min, max) ->
            if (min == null && max == null) null else "${min ?: "–"} – ${max ?: "–"}"
        }
    }

    val baseProfile = original.profile ?: StyleProfileData()
    val importedProfile = originalImport.profile ?: StyleProfileData()
    val localProfile = previous.profile ?: StyleProfileData()
    val newProfile = incoming.profile ?: StyleProfileData()
    val profile =
        StyleProfileData(
            choose("aroma", baseProfile.aroma, importedProfile.aroma, localProfile.aroma, newProfile.aroma),
            choose("look", baseProfile.look, importedProfile.look, localProfile.look, newProfile.look),
            choose("flavor", baseProfile.flavor, importedProfile.flavor, localProfile.flavor, newProfile.flavor),
            choose("mouthfeel", baseProfile.mouthfeel, importedProfile.mouthfeel, localProfile.mouthfeel, newProfile.mouthfeel),
            choose("examples", baseProfile.examples, importedProfile.examples, localProfile.examples, newProfile.examples),
        ).takeUnless { it == StyleProfileData() }

    val baseVitals = original.vitals ?: StyleVitalsData()
    val importedVitals = originalImport.vitals ?: StyleVitalsData()
    val localVitals = previous.vitals ?: StyleVitalsData()
    val newVitals = incoming.vitals ?: StyleVitalsData()
    val (ogMin, ogMax) =
        range(
            "og",
            baseVitals.ogMin to baseVitals.ogMax,
            importedVitals.ogMin to importedVitals.ogMax,
            localVitals.ogMin to localVitals.ogMax,
            newVitals.ogMin to newVitals.ogMax,
        )
    val (fgMin, fgMax) =
        range(
            "fg",
            baseVitals.fgMin to baseVitals.fgMax,
            importedVitals.fgMin to importedVitals.fgMax,
            localVitals.fgMin to localVitals.fgMax,
            newVitals.fgMin to newVitals.fgMax,
        )
    val (abvMin, abvMax) =
        range(
            "abv",
            baseVitals.abvMin to baseVitals.abvMax,
            importedVitals.abvMin to importedVitals.abvMax,
            localVitals.abvMin to localVitals.abvMax,
            newVitals.abvMin to newVitals.abvMax,
        )
    val (ibuMin, ibuMax) =
        range(
            "ibu",
            baseVitals.ibuMin to baseVitals.ibuMax,
            importedVitals.ibuMin to importedVitals.ibuMax,
            localVitals.ibuMin to localVitals.ibuMax,
            newVitals.ibuMin to newVitals.ibuMax,
        )
    val (ebcMin, ebcMax) =
        range(
            "ebc",
            baseVitals.ebcMin to baseVitals.ebcMax,
            importedVitals.ebcMin to importedVitals.ebcMax,
            localVitals.ebcMin to localVitals.ebcMax,
            newVitals.ebcMin to newVitals.ebcMax,
        )
    val vitals =
        StyleVitalsData(ogMin, ogMax, fgMin, fgMax, abvMin, abvMax, ibuMin, ibuMax, ebcMin, ebcMax)
            .takeUnless { it == StyleVitalsData() }

    return incoming.copy(
        notes = choose("notes", original.notes, originalImport.notes, previous.notes, incoming.notes),
        updatedNotes =
            choose(
                "updatedNotes",
                original.updatedNotes,
                originalImport.updatedNotes,
                previous.updatedNotes,
                incoming.updatedNotes,
            ),
        profile = profile,
        vitals = vitals,
    )
}

private fun equivalent(
    first: String?,
    second: String?,
): Boolean = first.orEmpty().filterNot(Char::isWhitespace) == second.orEmpty().filterNot(Char::isWhitespace)
