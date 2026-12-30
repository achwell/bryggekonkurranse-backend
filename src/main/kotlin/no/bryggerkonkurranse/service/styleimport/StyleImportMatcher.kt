package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite

internal object StyleImportMatcher {
    fun categoryKey(
        category: StyleCategoryData,
        positionalCodes: Boolean,
    ) = if (positionalCodes) category.name.filterNot(Char::isWhitespace) else category.number.toString()

    fun styleKey(
        style: BeerStyleData,
        positionalCodes: Boolean,
    ) = if (positionalCodes) style.name.filterNot(Char::isWhitespace) else style.code

    fun storedCategoryKey(
        category: StyleCategoryData,
        matchingKey: String,
        hasImportSource: Boolean,
    ): String = if (hasImportSource && category.number == 35 && category.name == "APPENDIX B: LOCAL STYLES") "99" else matchingKey

    fun storedStyleKey(
        style: BeerStyleData,
        categoryNumber: Int,
        hasImportSource: Boolean,
        positionalCodes: Boolean,
        importFileStylesByKey: Map<String, List<BeerStyleData>>,
        matchingStyleKey: (BeerStyleData) -> String,
    ): String {
        if (!hasImportSource || positionalCodes) return matchingStyleKey(style)
        val legacyCode = Regex("[MC]$categoryNumber([A-Z])").matchEntire(style.code)?.groupValues?.get(1)
        val importedStyle = legacyCode?.let { importFileStylesByKey[it]?.singleOrNull() }
        return legacyCode?.takeIf { importedStyle?.name == style.name } ?: matchingStyleKey(style)
    }

    fun hasMatchingStyle(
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
}
