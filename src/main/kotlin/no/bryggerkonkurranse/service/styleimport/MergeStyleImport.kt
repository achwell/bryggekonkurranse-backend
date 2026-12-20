package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportConflict
import no.bryggerkonkurranse.model.StyleVersionWrite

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
    StyleThreeWayMerge(
        incoming = incoming,
        previous = previous,
        original = original,
        originalImport = originalImport,
        category = category,
        conflicts = conflicts,
        choices = choices,
    ).merge()
