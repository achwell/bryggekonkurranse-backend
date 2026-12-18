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

private data class CategoryMergeContext(
    val category: StyleCategoryData,
    val savedStylesByKey: Map<String, List<BeerStyleData>>,
    val importFileStylesByKey: Map<String, List<BeerStyleData>>,
    val sourceStylesByKey: Map<String, List<BeerStyleData>>,
    val matchingStyleKey: (BeerStyleData) -> String,
    val conflicts: MutableList<StyleImportConflict>,
    val choices: Map<String, StyleImportChoice>,
)

private fun categoryKey(
    category: StyleCategoryData,
    positionalCodes: Boolean,
) = if (positionalCodes) category.name.filterNot(Char::isWhitespace) else category.number.toString()

private fun styleKey(
    style: BeerStyleData,
    positionalCodes: Boolean,
) = if (positionalCodes) style.name.filterNot(Char::isWhitespace) else style.code

private fun storedCategoryKey(
    category: StyleCategoryData,
    matchingKey: String,
    hasImportSource: Boolean,
): String =
    if (hasImportSource && category.number == 35 && category.name == "APPENDIX B: LOCAL STYLES") {
        "99"
    } else {
        matchingKey
    }

private fun storedStyleKey(
    style: BeerStyleData,
    categoryNumber: Int,
    hasImportSource: Boolean,
    positionalCodes: Boolean,
    importFileStylesByKey: Map<String, List<BeerStyleData>>,
    matchingStyleKey: (BeerStyleData) -> String,
): String {
    if (!hasImportSource || positionalCodes) return matchingStyleKey(style)

    val legacyCodePrefix = Regex("[MC]$categoryNumber([A-Z])")
    val legacyCode = legacyCodePrefix.matchEntire(style.code)?.groupValues?.get(1)
    val importedStyle = legacyCode?.let { importFileStylesByKey[it]?.singleOrNull() }
    return legacyCode?.takeIf { importedStyle?.name == style.name } ?: matchingStyleKey(style)
}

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
    val matchingCategoryKey = { category: StyleCategoryData -> categoryKey(category, positionalCodes) }
    val matchingStyleKey = { style: BeerStyleData -> styleKey(style, positionalCodes) }

    // The bundled BJCP versions were seeded with an earlier numbering scheme.
    val savedCategoryKey = { category: StyleCategoryData ->
        storedCategoryKey(category = category, matchingKey = matchingCategoryKey(category), hasImportSource = importSource != null)
    }
    val savedCategoriesByKey = previous.groupBy(savedCategoryKey)
    val originalSourceCategoriesByKey = source?.categories.orEmpty().groupBy(savedCategoryKey)
    val importSourceCategoriesByKey = importSource?.categories.orEmpty().groupBy(matchingCategoryKey)
    val incomingCategoryCountsByKey = incoming.categories.groupingBy(matchingCategoryKey).eachCount()
    val conflicts = mutableListOf<StyleImportConflict>()

    val categories =
        incoming.categories.map { category ->
            val key = matchingCategoryKey(category)
            val savedCategory = savedCategoriesByKey[key]?.singleOrNull() ?: return@map category
            if (incomingCategoryCountsByKey[key] != 1) return@map category
            val importFileStylesByKey =
                importSourceCategoriesByKey[key]
                    ?.singleOrNull()
                    ?.styles
                    .orEmpty()
                    .groupBy(matchingStyleKey)
            val legacyStyleKey = { style: BeerStyleData ->
                storedStyleKey(
                    style = style,
                    categoryNumber = category.number,
                    hasImportSource = importSource != null,
                    positionalCodes = positionalCodes,
                    importFileStylesByKey = importFileStylesByKey,
                    matchingStyleKey = matchingStyleKey,
                )
            }
            val savedStylesByKey = savedCategory.styles.groupBy(legacyStyleKey)
            val sourceStylesByKey =
                originalSourceCategoriesByKey[key]
                    ?.singleOrNull()
                    ?.styles
                    .orEmpty()
                    .groupBy(legacyStyleKey)
            mergeCategory(
                CategoryMergeContext(
                    category = category,
                    savedStylesByKey = savedStylesByKey,
                    importFileStylesByKey = importFileStylesByKey,
                    sourceStylesByKey = sourceStylesByKey,
                    matchingStyleKey = matchingStyleKey,
                    conflicts = conflicts,
                    choices = choices,
                ),
            )
        }
    return MergedStyleImport(incoming.copy(categories = categories), conflicts)
}

private fun mergeCategory(context: CategoryMergeContext): StyleCategoryData {
    val requestedStyleCountsByKey =
        context.category.styles
            .groupingBy(context.matchingStyleKey)
            .eachCount()
    val styles =
        context.category.styles.map { style ->
            mergeCategoryStyle(
                style = style,
                key = context.matchingStyleKey(style),
                requestedStyleCountsByKey = requestedStyleCountsByKey,
                context = context,
            )
        }
    return context.category.copy(styles = styles)
}

private fun mergeCategoryStyle(
    style: BeerStyleData,
    key: String,
    requestedStyleCountsByKey: Map<String, Int>,
    context: CategoryMergeContext,
): BeerStyleData {
    // A duplicate in either the saved data or incoming category is ambiguous, so leave it untouched.
    if (requestedStyleCountsByKey[key] != 1) return style
    val savedStyle = context.savedStylesByKey[key]?.singleOrNull()
    if (savedStyle == null) {
        val sameName =
            context.savedStylesByKey.values
                .flatten()
                .filter { it.name.trim().equals(style.name.trim(), ignoreCase = true) }
        return sameName.singleOrNull()?.let { previous ->
            style.copy(entryFields = previous.entryFields.ifEmpty { style.entryFields })
        } ?: style
    }

    val styleWithInheritedFields = style.copy(entryFields = savedStyle.entryFields.ifEmpty { style.entryFields })
    val originalSourceStyle = context.sourceStylesByKey[key]?.singleOrNull() ?: return styleWithInheritedFields
    val originalImportFileStyle = context.importFileStylesByKey[key]?.singleOrNull() ?: originalSourceStyle
    return mergeStyle(
        incoming = styleWithInheritedFields,
        previous = savedStyle,
        original = originalSourceStyle,
        originalImport = originalImportFileStyle,
        category = context.category.number,
        conflicts = context.conflicts,
        choices = context.choices,
    )
}

private fun mergeStyle(
    incoming: BeerStyleData,
    previous: BeerStyleData,
    original: BeerStyleData,
    originalImport: BeerStyleData,
    category: Int,
    conflicts: MutableList<StyleImportConflict>,
    choices: Map<String, StyleImportChoice>,
): BeerStyleData =
    StyleMerge(
        incoming = incoming,
        previous = previous,
        original = original,
        originalImport = originalImport,
        category = category,
        conflicts = conflicts,
        choices = choices,
    ).merge()

private class StyleMerge(
    private val incoming: BeerStyleData,
    private val previous: BeerStyleData,
    private val original: BeerStyleData,
    private val originalImport: BeerStyleData,
    private val category: Int,
    private val conflicts: MutableList<StyleImportConflict>,
    private val choices: Map<String, StyleImportChoice>,
) {
    fun merge(): BeerStyleData {
        val profile =
            mergeProfile(
                original = original,
                originalImport = originalImport,
                previous = previous,
                incoming = incoming,
                choose = ::choose,
            )
        val vitals =
            mergeVitals(
                original = original,
                originalImport = originalImport,
                previous = previous,
                incoming = incoming,
                range = ::mergeRange,
            )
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

    // Prefer fresh imported text unless a local edit needs to be kept or reviewed.
    private fun choose(
        field: String,
        storedSource: String?,
        parsedSource: String?,
        local: String?,
        fresh: String?,
    ): String? {
        if (equivalent(local, storedSource)) return fresh
        if (equivalent(local, fresh) || equivalent(fresh, parsedSource)) return local
        return resolveConflict(field, parsedSource, local, fresh) { it }
    }

    private fun mergeRange(
        field: String,
        stored: Pair<Double?, Double?>,
        parsed: Pair<Double?, Double?>,
        local: Pair<Double?, Double?>,
        fresh: Pair<Double?, Double?>,
    ): Pair<Double?, Double?> {
        val localMinimumChanged = local.first != stored.first
        val localMaximumChanged = local.second != stored.second
        val freshMinimumChanged = fresh.first != parsed.first
        val freshMaximumChanged = fresh.second != parsed.second
        val mergedMinimum = if (localMinimumChanged) local.first else fresh.first
        val mergedMaximum = if (localMaximumChanged) local.second else fresh.second
        val hasConflictingChanges =
            hasConflictingRangeEdits(local, fresh, localMinimumChanged, localMaximumChanged, freshMinimumChanged, freshMaximumChanged)
        if (!hasConflictingChanges && isValidRange(mergedMinimum, mergedMaximum)) return mergedMinimum to mergedMaximum
        return resolveConflict(field, parsed, local, fresh) { [min, max] ->
            if (min == null && max == null) null else "${min ?: "–"} – ${max ?: "–"}"
        }
    }

    private fun hasConflictingRangeEdits(
        local: Pair<Double?, Double?>,
        fresh: Pair<Double?, Double?>,
        localMinimumChanged: Boolean,
        localMaximumChanged: Boolean,
        freshMinimumChanged: Boolean,
        freshMaximumChanged: Boolean,
    ) = (localMinimumChanged && freshMinimumChanged && local.first != fresh.first) ||
        (localMaximumChanged && freshMaximumChanged && local.second != fresh.second)

    private fun isValidRange(
        minimum: Double?,
        maximum: Double?,
    ) = minimum == null || maximum == null || minimum <= maximum

    private fun <T> resolveConflict(
        field: String,
        source: T,
        local: T,
        fresh: T,
        display: (T) -> String?,
    ): T {
        val key = "$category:${incoming.code}:$field"
        conflicts +=
            StyleImportConflict(
                key = key,
                categoryNumber = category,
                styleCode = incoming.code,
                styleName = incoming.name,
                field = field,
                source = display(source),
                local = display(local),
                incoming = display(fresh),
            )
        return if (choices[key] == StyleImportChoice.LOCAL) local else fresh
    }
}

private fun mergeProfile(
    original: BeerStyleData,
    originalImport: BeerStyleData,
    previous: BeerStyleData,
    incoming: BeerStyleData,
    choose: (String, String?, String?, String?, String?) -> String?,
): StyleProfileData? {
    (val aroma, val look, val flavor, val mouthfeel, val examples) = original.profile ?: StyleProfileData()
    (val aroma1 = aroma, val look1 = look, val flavor1 = flavor, val mouthfeel1 = mouthfeel, val examples1 = examples) =
        originalImport.profile
            ?: StyleProfileData()
    (val aroma2 = aroma, val look2 = look, val flavor2 = flavor, val mouthfeel2 = mouthfeel, val examples2 = examples) =
        previous.profile
            ?: StyleProfileData()
    (val aroma3 = aroma, val look3 = look, val flavor3 = flavor, val mouthfeel3 = mouthfeel, val examples3 = examples) =
        incoming.profile
            ?: StyleProfileData()
    return StyleProfileData(
        aroma = choose("aroma", aroma, aroma1, aroma2, aroma3),
        look = choose("look", look, look1, look2, look3),
        flavor = choose("flavor", flavor, flavor1, flavor2, flavor3),
        mouthfeel = choose("mouthfeel", mouthfeel, mouthfeel1, mouthfeel2, mouthfeel3),
        examples = choose("examples", examples, examples1, examples2, examples3),
    ).takeUnless { it == StyleProfileData() }
}

private fun mergeVitals(
    original: BeerStyleData,
    originalImport: BeerStyleData,
    previous: BeerStyleData,
    incoming: BeerStyleData,
    range:
        (String, Pair<Double?, Double?>, Pair<Double?, Double?>, Pair<Double?, Double?>, Pair<Double?, Double?>) -> Pair<Double?, Double?>,
): StyleVitalsData? {
    (
        val ogMin1 = ogMin,
        val ogMax1 = ogMax,
        val fgMin1 = fgMin,
        val fgMax1 = fgMax,
        val abvMin1 = abvMin,
        val abvMax1 = abvMax,
        val ibuMin1 = ibuMin,
        val ibuMax1 = ibuMax,
        val ebcMin1 = ebcMin,
        val ebcMax1 = ebcMax,
    ) =
        original.vitals
            ?: StyleVitalsData()
    (
        val ogMin2 = ogMin,
        val ogMax2 = ogMax,
        val fgMin2 = fgMin,
        val fgMax2 = fgMax,
        val abvMin2 = abvMin,
        val abvMax2 = abvMax,
        val ibuMin2 = ibuMin,
        val ibuMax2 = ibuMax,
        val ebcMin2 = ebcMin,
        val ebcMax2 = ebcMax,
    ) =
        originalImport.vitals
            ?: StyleVitalsData()
    (
        val ogMin3 = ogMin,
        val ogMax3 = ogMax,
        val fgMin3 = fgMin,
        val fgMax3 = fgMax,
        val abvMin3 = abvMin,
        val abvMax3 = abvMax,
        val ibuMin3 = ibuMin,
        val ibuMax3 = ibuMax,
        val ebcMin3 = ebcMin,
        val ebcMax3 = ebcMax,
    ) =
        previous.vitals
            ?: StyleVitalsData()
    (
        val ogMin4 = ogMin,
        val ogMax4 = ogMax,
        val fgMin4 = fgMin,
        val fgMax4 = fgMax,
        val abvMin4 = abvMin,
        val abvMax4 = abvMax,
        val ibuMin4 = ibuMin,
        val ibuMax4 = ibuMax,
        val ebcMin4 = ebcMin,
        val ebcMax4 = ebcMax,
    ) =
        incoming.vitals
            ?: StyleVitalsData()

    fun mergeRange(
        field: String,
        sourceMin: Double?,
        sourceMax: Double?,
        importedMin: Double?,
        importedMax: Double?,
        localMin: Double?,
        localMax: Double?,
        freshMin: Double?,
        freshMax: Double?,
    ) = range(field, sourceMin to sourceMax, importedMin to importedMax, localMin to localMax, freshMin to freshMax)

    val [ogMin, ogMax] = mergeRange("og", ogMin1, ogMax1, ogMin2, ogMax2, ogMin3, ogMax3, ogMin4, ogMax4)
    val [fgMin, fgMax] = mergeRange("fg", fgMin1, fgMax1, fgMin2, fgMax2, fgMin3, fgMax3, fgMin4, fgMax4)
    val [abvMin, abvMax] = mergeRange("abv", abvMin1, abvMax1, abvMin2, abvMax2, abvMin3, abvMax3, abvMin4, abvMax4)
    val [ibuMin, ibuMax] = mergeRange("ibu", ibuMin1, ibuMax1, ibuMin2, ibuMax2, ibuMin3, ibuMax3, ibuMin4, ibuMax4)
    val [ebcMin, ebcMax] = mergeRange("ebc", ebcMin1, ebcMax1, ebcMin2, ebcMax2, ebcMin3, ebcMax3, ebcMin4, ebcMax4)
    return StyleVitalsData(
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
    ).takeUnless { it == StyleVitalsData() }
}

private fun equivalent(
    first: String?,
    second: String?,
): Boolean = first.orEmpty().filterNot(Char::isWhitespace) == second.orEmpty().filterNot(Char::isWhitespace)
