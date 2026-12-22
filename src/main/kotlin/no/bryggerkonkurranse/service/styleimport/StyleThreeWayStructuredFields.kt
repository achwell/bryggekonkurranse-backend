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
        range:
            (String, Pair<Double?, Double?>, Pair<Double?, Double?>, Pair<Double?, Double?>, Pair<Double?, Double?>) -> Pair<Double?, Double?>,
    ): StyleVitalsData? {
        val source = original.vitals ?: StyleVitalsData()
        val imported = originalImport.vitals ?: StyleVitalsData()
        val local = previous.vitals ?: StyleVitalsData()
        val fresh = incoming.vitals ?: StyleVitalsData()
        fun mergeRange(field: String, sourceMin: Double?, sourceMax: Double?, importedMin: Double?, importedMax: Double?, localMin: Double?, localMax: Double?, freshMin: Double?, freshMax: Double?) =
            range(field, sourceMin to sourceMax, importedMin to importedMax, localMin to localMax, freshMin to freshMax)

        val (ogMin, ogMax) = mergeRange("og", source.ogMin, source.ogMax, imported.ogMin, imported.ogMax, local.ogMin, local.ogMax, fresh.ogMin, fresh.ogMax)
        val (fgMin, fgMax) = mergeRange("fg", source.fgMin, source.fgMax, imported.fgMin, imported.fgMax, local.fgMin, local.fgMax, fresh.fgMin, fresh.fgMax)
        val (abvMin, abvMax) = mergeRange("abv", source.abvMin, source.abvMax, imported.abvMin, imported.abvMax, local.abvMin, local.abvMax, fresh.abvMin, fresh.abvMax)
        val (ibuMin, ibuMax) = mergeRange("ibu", source.ibuMin, source.ibuMax, imported.ibuMin, imported.ibuMax, local.ibuMin, local.ibuMax, fresh.ibuMin, fresh.ibuMax)
        val (ebcMin, ebcMax) = mergeRange("ebc", source.ebcMin, source.ebcMax, imported.ebcMin, imported.ebcMax, local.ebcMin, local.ebcMax, fresh.ebcMin, fresh.ebcMax)
        return StyleVitalsData(ogMin, ogMax, fgMin, fgMax, abvMin, abvMax, ibuMin, ibuMax, ebcMin, ebcMax)
            .takeUnless { it == StyleVitalsData() }
    }
}
