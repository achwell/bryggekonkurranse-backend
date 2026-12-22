package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData

/** Parses the five add-on styles whose category headings have broken glyphs in the Norbrygg PDF. */
internal object NorbryggPdfAdditions {
    private val names = listOf("Frukt/grønnsaksøl", "Krydret øl", "Trelagret øl", "Andre røykøl", "Andre tilsetninger")

    fun parse(lines: List<String>): List<BeerStyleData> {
        val lastRegularStyle = lines.indexOfLast { it.startsWith("12C ") }
        val start = lines.indexOfFirstFrom(lastRegularStyle.coerceAtLeast(0)) { it == "Eksempler" }
        if (start < 0) return emptyList()
        val body = lines.drop(start + 1)
        val updates = body.indices.filter { NorbryggStyleBlockParser.isUpdate(body[it]) }
        return updates.take(names.size).mapIndexedNotNull { index, lineIndex ->
            val end = updates.getOrNull(index + 1) ?: body.size
            val fragment = body.subList(lineIndex, end)
            NorbryggStyleBlockParser.parse((index + 1).toString(), names[index], fragment)
        }
    }

    private inline fun <T> List<T>.indexOfFirstFrom(
        start: Int,
        predicate: (T) -> Boolean,
    ): Int {
        for (index in start until size) if (predicate(this[index])) return index
        return -1
    }
}
