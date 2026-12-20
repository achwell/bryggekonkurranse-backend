package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportConflict
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVitalsData

internal class StyleThreeWayMerge(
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
