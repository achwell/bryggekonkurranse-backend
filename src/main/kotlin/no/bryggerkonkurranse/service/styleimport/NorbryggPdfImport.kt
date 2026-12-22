package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite

private val norbryggStyleHeading = Regex("""^(\d{1,2})([A-Z])\s+(.+)$""")
private val norbryggCategoryHeading = Regex("""^(\d{1,2})\s+(.+)$""")

internal fun norbryggPdf(
    text: String,
    edition: String,
): StyleVersionWrite {
    val lines =
        text
            .lineSequence()
            .map { it.replace('\u00a0', ' ').trim() }
            .filter(String::isNotEmpty)
            .toList()
    val firstStats = lines.indexOf("OG FG Alk. % IBU EBC")
    require(firstStats > 0)
    val start = (firstStats - 1 downTo 0).first { norbryggCategoryHeading.matches(lines[it]) }
    val categories = mutableListOf<StyleCategoryData>()
    val stylesByCategory = linkedMapOf<Int, MutableList<BeerStyleData>>()
    val categoryNames = linkedMapOf<Int, String>()
    var activeCategory: Int? = null
    var activeStyle: MutableList<String>? = null
    val parsedBlocks = mutableListOf<Pair<Int, List<String>>>()

    fun finishStyle() {
        activeStyle?.let { block -> activeCategory?.let { parsedBlocks += it to block.toList() } }
        activeStyle = null
    }
    for (line in lines.drop(start)) {
        val styleMatch = norbryggStyleHeading.matchEntire(line)
        val categoryMatch = norbryggCategoryHeading.matchEntire(line)
        when {
            styleMatch != null -> {
                finishStyle()
                val category = styleMatch.groupValues[1].toInt()
                activeCategory = category
                categoryNames.putIfAbsent(category, "")
                activeStyle = mutableListOf(line)
            }

            categoryMatch != null -> {
                finishStyle()
                activeCategory = categoryMatch.groupValues[1].toInt()
                categoryNames.putIfAbsent(activeCategory, categoryMatch.groupValues[2])
            }

            activeStyle != null -> {
                activeStyle!!.add(line)
            }
        }
    }
    finishStyle()

    parsedBlocks.forEach { [category, block] ->
        val header = norbryggStyleHeading.matchEntire(block.first()) ?: return@forEach
        stylesByCategory.getOrPut(category) { mutableListOf() } +=
            NorbryggStyleBlockParser.parse(
                code = header.groupValues[2],
                name = header.groupValues[3],
                lines = block.drop(1),
            )
    }
    require(stylesByCategory.isNotEmpty())
    stylesByCategory.forEach { [number, styles] ->
        val name = categoryNames[number].orEmpty()
        require(name.isNotBlank() && styles.isNotEmpty())
        categories += StyleCategoryData(number, name, styles)
    }

    // Add-on category headings use the PDF's broken custom glyph map. Their order and names
    // are stable in this edition; the text blocks and descriptions below are read from the PDF.
    val additions = NorbryggPdfAdditions.parse(lines)
    if (additions.isNotEmpty()) categories += StyleCategoryData(13, "Tilsetninger i basis typedefinisjoner", additions)
    require(categories.isNotEmpty())
    return StyleVersionWrite(edition, categories)
}
