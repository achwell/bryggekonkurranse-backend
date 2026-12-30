package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVitalsData
import java.time.LocalDate

internal object NorbryggStyleBlockParser {
    private val updatedPattern = Regex("""^Oppdatert:\s*(\d{4}-\d{2}-\d{2})\.?\s*(.*)$""")

    fun isUpdate(line: String) = updatedPattern.matches(line)

    fun parse(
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
            val update = updatedPattern.matchEntire(line)
            val section = section(line)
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
                    vitals = NorbryggVitalsParser.parse(line)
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
        return BeerStyleData(
            code = code,
            name = name,
            updated = updated,
            updatedNotes = updatedNotes,
            notes = value("notes"),
            vitals = vitals,
            profile = StyleProfileData(value("aroma"), value("look"), value("flavor"), value("mouthfeel"), value("examples")),
        )
    }

    private fun section(line: String): String? =
        when (line) {
            "Aroma", $$"$URPD" -> "aroma"
            "Farge/utseende", ")DUJH\u0012XWVHHQGH" -> "look"
            "Smak", $$"$PDN" -> "flavor"
            "Kropp", ".URSS" -> "mouthfeel"
            "Eksempler", "(NVHPSOHU" -> "examples"
            else -> null
        }
}
