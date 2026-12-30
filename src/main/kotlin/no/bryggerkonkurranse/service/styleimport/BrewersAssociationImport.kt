package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite

private val contentsEntry = Regex("""^(.+?)\s*\.{3,}\s*\d+$""")

private data class BaCategory(
    val name: String,
    val styles: MutableList<BeerStyleData> = mutableListOf(),
)

internal fun brewersAssociation(text: String): StyleVersionWrite {
    val lines =
        text
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .toList()
    val versionHeading = Regex("""^(\d{4}) Beer Style Guidelines$""")
    val label = requireNotNull(lines.take(10).firstNotNullOfOrNull(versionHeading::matchEntire)).groupValues[1]
    val contents = lines.indexOf("Table of Contents").also { require(it >= 0) }
    val bodyStart = lines.indexOf("ALE STYLES").also { require(it > contents) }
    val headings = lines.subList(contents + 1, bodyStart).mapNotNull { contentsEntry.matchEntire(it)?.groupValues?.get(1) }
    require(headings.size >= 20)
    val body = lines.drop(bodyStart)
    val located = mutableListOf<Triple<String, Int, Int>>()
    var next = 0
    for (name in headings) {
        val key = name.headingKey()
        val start =
            (next until body.size).firstOrNull { line ->
                (1..3).any { count -> body.subList(line, (line + count).coerceAtMost(body.size)).joinToString("").headingKey() == key }
            } ?: throw IllegalArgumentException("Missing BA heading")
        val count = (1..3).first { body.subList(start, (start + it).coerceAtMost(body.size)).joinToString("").headingKey() == key }
        located += Triple(name, start, count)
        next = start + count
    }
    val groups = mutableListOf<BaCategory>()
    for ([index, heading] in located.withIndex()) {
        val [name, start, count] = heading
        if (" Origin " in " $name ") {
            groups += BaCategory(name)
        } else if (name !in setOf("Ale Styles", "Lager Styles", "Hybrid/Mixed Lagers or Ales")) {
            val styles = requireNotNull(groups.lastOrNull()).styles
            val stop = located.getOrNull(index + 1)?.second ?: body.size
            styles +=
                BrewersAssociationStyleParser.parse(
                    "S" + (styles.size + 1).toString().padStart(2, '0'),
                    name,
                    body.subList(start + count, stop),
                )
        }
    }
    require(groups.isNotEmpty() && groups.all { it.styles.isNotEmpty() })
    return StyleVersionWrite(
        label = label,
        categories =
            groups.mapIndexed { index, (name, styles) ->
                StyleCategoryData(number = index + 1, name = name, styles = styles)
            },
    )
}

private fun String.headingKey() = lowercase().filter(Char::isLetterOrDigit)
