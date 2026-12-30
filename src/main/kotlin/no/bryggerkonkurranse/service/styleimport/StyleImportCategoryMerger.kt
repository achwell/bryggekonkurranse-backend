package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportConflict

internal data class CategoryMergeContext(
    val category: StyleCategoryData,
    val savedStylesByKey: Map<String, List<BeerStyleData>>,
    val importFileStylesByKey: Map<String, List<BeerStyleData>>,
    val sourceStylesByKey: Map<String, List<BeerStyleData>>,
    val matchingStyleKey: (BeerStyleData) -> String,
    val conflicts: MutableList<StyleImportConflict>,
    val choices: Map<String, StyleImportChoice>,
)

internal class StyleImportCategoryMerger(
    private val context: CategoryMergeContext,
) {
    fun merge(): StyleCategoryData {
        val requestedStyleCountsByKey =
            context.category.styles
                .groupingBy(context.matchingStyleKey)
                .eachCount()
        val styles =
            context.category.styles.map { style ->
                mergeStyle(style, context.matchingStyleKey(style), requestedStyleCountsByKey)
            }
        return context.category.copy(styles = styles)
    }

    private fun mergeStyle(
        style: BeerStyleData,
        key: String,
        requestedStyleCountsByKey: Map<String, Int>,
    ): BeerStyleData {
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
        return StyleThreeWayMerge(
            incoming = styleWithInheritedFields,
            previous = savedStyle,
            original = originalSourceStyle,
            originalImport = originalImportFileStyle,
            category = context.category.number,
            conflicts = context.conflicts,
            choices = context.choices,
        ).merge()
    }
}
