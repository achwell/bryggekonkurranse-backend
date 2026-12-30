package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVitalsData

internal object StyleThreeWayStructuredFields {
    fun mergeProfile(
        original: BeerStyleData,
        originalImport: BeerStyleData,
        previous: BeerStyleData,
        incoming: BeerStyleData,
        choose: (String, String?, String?, String?, String?) -> String?,
    ): StyleProfileData? {
        (val aroma, val look, val flavor, val mouthfeel, val examples) = original.profile ?: StyleProfileData()
        (val aroma1 = aroma, val look1 = look, val flavor1 = flavor, val mouthfeel1 = mouthfeel, val examples1 = examples) =
            originalImport.profile ?: StyleProfileData()
        (val aroma2 = aroma, val look2 = look, val flavor2 = flavor, val mouthfeel2 = mouthfeel, val examples2 = examples) =
            previous.profile ?: StyleProfileData()
        (val aroma3 = aroma, val look3 = look, val flavor3 = flavor, val mouthfeel3 = mouthfeel, val examples3 = examples) =
            incoming.profile ?: StyleProfileData()
        return StyleProfileData(
            aroma = choose("aroma", aroma, aroma1, aroma2, aroma3),
            look = choose("look", look, look1, look2, look3),
            flavor = choose("flavor", flavor, flavor1, flavor2, flavor3),
            mouthfeel = choose("mouthfeel", mouthfeel, mouthfeel1, mouthfeel2, mouthfeel3),
            examples = choose("examples", examples, examples1, examples2, examples3),
        ).takeUnless { it == StyleProfileData() }
    }

    fun mergeVitals(
        original: BeerStyleData,
        originalImport: BeerStyleData,
        previous: BeerStyleData,
        incoming: BeerStyleData,
        range: (
            String,
            Pair<Double?, Double?>,
            Pair<Double?, Double?>,
            Pair<Double?, Double?>,
            Pair<Double?, Double?>,
        ) -> Pair<Double?, Double?>,
    ): StyleVitalsData? {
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
        ) = original.vitals ?: StyleVitalsData()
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
        ) = originalImport.vitals ?: StyleVitalsData()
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
        ) = previous.vitals ?: StyleVitalsData()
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
        ) = incoming.vitals ?: StyleVitalsData()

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

        val [ogMin, ogMax] = mergeRange("og", ogMin4, ogMax4, ogMin3, ogMax3, ogMin2, ogMax2, ogMin1, ogMax1)
        val [fgMin, fgMax] = mergeRange("fg", fgMin4, fgMax4, fgMin3, fgMax3, fgMin2, fgMax2, fgMin1, fgMax1)
        val [abvMin, abvMax] = mergeRange("abv", abvMin4, abvMax4, abvMin3, abvMax3, abvMin2, abvMax2, abvMin1, abvMax1)
        val [ibuMin, ibuMax] = mergeRange("ibu", ibuMin4, ibuMax4, ibuMin3, ibuMax3, ibuMin2, ibuMax2, ibuMin1, ibuMax1)
        val [ebcMin, ebcMax] = mergeRange("ebc", ebcMin4, ebcMax4, ebcMin3, ebcMax3, ebcMin2, ebcMax2, ebcMin1, ebcMax1)
        return StyleVitalsData(ogMin, ogMax, fgMin, fgMax, abvMin, abvMax, ibuMin, ibuMax, ebcMin, ebcMax)
            .takeUnless { it == StyleVitalsData() }
    }
}
