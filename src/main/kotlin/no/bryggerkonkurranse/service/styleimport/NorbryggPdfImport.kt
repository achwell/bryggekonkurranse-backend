package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.model.StyleVitalsData
import java.time.LocalDate

private val norbryggStyleHeading = Regex("""^(\d{1,2})([A-Z])\s+(.+)$""")
private val norbryggCategoryHeading = Regex("""^(\d{1,2})\s+(.+)$""")
private val norbryggUpdated = Regex("""^Oppdatert:\s*(\d{4}-\d{2}-\d{2})\.?\s*(.*)$""")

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

            else -> {
                Unit
            }
        }
    }
    finishStyle()

    parsedBlocks.forEach { [category, block] ->
        val header = norbryggStyleHeading.matchEntire(block.first()) ?: return@forEach
        stylesByCategory.getOrPut(category) { mutableListOf() } +=
            parseNorbryggBlock(
                category = category,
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
    val additions = parseNorbryggAdditions(lines)
    if (additions.isNotEmpty()) categories += StyleCategoryData(13, "Tilsetninger i basis typedefinisjoner", additions)
    require(categories.isNotEmpty())
    return StyleVersionWrite(edition, categories)
}

private fun parseNorbryggBlock(
    category: Int,
    code: String,
    name: String,
    lines: List<String>,
): BeerStyleData {
    val sections = linkedMapOf<String, MutableList<String>>()
    var current: String? = "notes"
    var updated: LocalDate? = null
    var updatedNotes: String? = null
    var vitals: StyleVitalsData? = null
    var statsNext = false
    lines.forEach { line ->
        val update = norbryggUpdated.matchEntire(line)
        val section = norbryggSection(line)
        when {
            update != null -> {
                updated = LocalDate.parse(update.groupValues[1])
                updatedNotes = update.groupValues[2].trim().ifEmpty { null }
                current = "notes"
            }

            line == "OG FG Alk. % IBU EBC" -> {
                statsNext = true
            }

            statsNext -> {
                vitals = parseNorbryggVitals(line)
                statsNext = false
                current = "notes"
            }

            section != null -> {
                current = section
            }

            current != null -> {
                sections.getOrPut(current) { mutableListOf() } += line
            }
        }
    }

    fun value(key: String) = sections[key]?.joinToString(" ")?.trim()?.takeIf(String::isNotEmpty)
    val note = value("notes")
    return BeerStyleData(
        code = code,
        name = name,
        updated = updated,
        updatedNotes = updatedNotes,
        notes = note,
        vitals = vitals,
        profile = StyleProfileData(value("aroma"), value("look"), value("flavor"), value("mouthfeel"), value("examples")),
    )
}

internal fun parseNorbryggVitals(line: String): StyleVitalsData? {
    val columns = line.trim().split(Regex("\\s+")).take(5)
    if (columns.size != 5) return null

    fun range(index: Int): Pair<Double?, Double?> {
        val column = columns[index]
        val values = Regex("""\d+(?:[,.]\d+)?""").findAll(column).map { it.value.replace(',', '.').toDoubleOrNull() }.toList()
        val minimum = values.firstOrNull()
        val maximum =
            when {
                values.size >= 2 -> values[1]
                column.contains('–') || column.contains('-') -> null
                else -> minimum
            }
        return minimum to maximum
    }
    (val first, val second) = range(0)
    (val first1 = first, val second1 = second) = range(1)
    (val first2 = first, val second2 = second) = range(2)
    (val first3 = first, val second3 = second) = range(3)
    (val first4 = first, val second4 = second) = range(4)

    fun gravity(value: Double?) = value?.let { if (it >= 100) it else it * 1000 }
    return StyleVitalsData(
        ogMin = gravity(first),
        ogMax = gravity(second),
        fgMin = gravity(first1),
        fgMax = gravity(second1),
        abvMin = first2,
        abvMax = second2,
        ibuMin = first3,
        ibuMax = second3,
        ebcMin = first4,
        ebcMax = second4,
    )
}

private fun norbryggSection(line: String): String? =
    when (line) {
        "Aroma", $$"$URPD" -> "aroma"
        "Farge/utseende", ")DUJH\u0012XWVHHQGH" -> "look"
        "Smak", $$"$PDN" -> "flavor"
        "Kropp", ".URSS" -> "mouthfeel"
        "Eksempler", "(NVHPSOHU" -> "examples"
        else -> null
    }

private val norbryggAddOnNames = listOf("Frukt/grønnsaksøl", "Krydret øl", "Trelagret øl", "Andre røykøl", "Andre tilsetninger")

private fun parseNorbryggAdditions(lines: List<String>): List<BeerStyleData> {
    val lastRegularStyle = lines.indexOfLast { it.startsWith("12C ") }
    val start = lines.indexOfFirstFrom(lastRegularStyle.coerceAtLeast(0)) { it == "Eksempler" }
    if (start < 0) return emptyList()
    val body = lines.drop(start + 1)
    val updates = body.indices.filter { norbryggUpdated.matches(body[it]) }
    return updates.take(5).mapIndexedNotNull { i, index ->
        val end = updates.getOrNull(i + 1) ?: body.size
        val name = norbryggAddOnNames.getOrNull(i) ?: return@mapIndexedNotNull null
        val fragment = body.subList(index, end)
        parseNorbryggBlock(13, (i + 1).toString(), name, fragment)
    }
}

private inline fun <T> List<T>.indexOfFirstFrom(
    start: Int,
    predicate: (T) -> Boolean,
): Int {
    for (i in start until size) if (predicate(this[i])) return i
    return -1
}
