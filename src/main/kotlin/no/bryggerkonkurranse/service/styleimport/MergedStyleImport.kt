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

internal fun mergeStyleImport(
    incoming: StyleVersionWrite,
    previous: List<StyleCategoryData>,
    source: StyleVersionWrite?,
    positionalCodes: Boolean,
    choices: Map<String, StyleImportChoice> = emptyMap(),
    importSource: StyleVersionWrite? = null,
): MergedStyleImport {
    val matchingCategoryKey = { category: StyleCategoryData -> StyleImportMatcher.categoryKey(category, positionalCodes) }
    val matchingStyleKey = { style: BeerStyleData -> StyleImportMatcher.styleKey(style, positionalCodes) }

    // The bundled BJCP versions were seeded with an earlier numbering scheme.
    val savedCategoryKey = { category: StyleCategoryData ->
        StyleImportMatcher
            .storedCategoryKey(category = category, matchingKey = matchingCategoryKey(category), hasImportSource = importSource != null)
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
                StyleImportMatcher.storedStyleKey(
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
            StyleImportCategoryMerger(
                CategoryMergeContext(
                    category = category,
                    savedStylesByKey = savedStylesByKey,
                    importFileStylesByKey = importFileStylesByKey,
                    sourceStylesByKey = sourceStylesByKey,
                    matchingStyleKey = matchingStyleKey,
                    conflicts = conflicts,
                    choices = choices,
                ),
            ).merge()
        }
    return MergedStyleImport(incoming.copy(categories = categories), conflicts)
}
