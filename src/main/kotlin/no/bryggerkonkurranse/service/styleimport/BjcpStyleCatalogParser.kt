package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite

internal object BjcpStyleCatalogParser {
    private val exportHeader = Regex("""^\d{1,2}\.\d{1,2}\.\d{4},.*Style Guidelines$""")
    private val categoryHeading = Regex("""^([CM]?)(\d{1,2})\. ([\p{Lu}\d][\p{Lu}\d &/'()–-]+)$""")
    private val styleHeading = Regex("""^([CMX]?)(\d{1,2})([A-Z])?\. (\S.*)$""")
    private val variantHeading = Regex("""^(Specialty IPA|Historical Beer): (\S.*)$""")

    private data class SourceStyle(
        val code: String,
        val name: String,
        val text: MutableList<String> = mutableListOf(),
    )

    private data class SourceCategory(
        val number: Int,
        val name: String,
        val styles: MutableList<SourceStyle> = mutableListOf(),
    )

    fun parse(
        text: String,
        beverage: BeverageType,
        edition: String,
    ): StyleVersionWrite {
        val lines =
            text
                .lineSequence()
                .map(String::trim)
                .filter { it.isNotEmpty() && !it.startsWith("https://styles.bjcp.org/") && !exportHeader.matches(it) }
        val prefix =
            when (beverage) {
                BeverageType.BEER -> ""
                BeverageType.MEAD -> "M"
                BeverageType.CIDER -> "C"
            }
        val categories = mutableListOf<SourceCategory>()
        var current: SourceStyle? = null
        var appendix = false
        for (line in lines) {
            if (line.startsWith("1. Styles Sorted Using") || line == "Style Index") {
                appendix = true
                current = null
            }
            val heading = categoryHeading.matchEntire(line)
            val style = styleHeading.matchEntire(line)
            val variant = variantHeading.matchEntire(line)
            val category = categories.lastOrNull()
            when {
                appendix && prefix.isEmpty() && style != null && style.groupValues[1] == "X" && style.groupValues[3].isEmpty() -> {
                    val local = category?.takeIf { it.number == 99 } ?: SourceCategory(99, "Local Styles").also(categories::add)
                    current = SourceStyle("X" + style.groupValues[2], style.groupValues[4]).also(local.styles::add)
                }

                appendix && category?.number != 99 -> {
                    continue
                }

                heading != null && heading.groupValues[1] == prefix && heading.groupValues[2].toInt() == categories.size + 1 -> {
                    categories += SourceCategory(heading.groupValues[2].toInt(), heading.groupValues[3])
                    current = null
                }

                !appendix && category != null && style != null && style.groupValues[1] == prefix &&
                    style.groupValues[2].toInt() == category.number && style.groupValues[3].isNotEmpty() -> {
                    val name = style.groupValues[4]
                    val code = style.groupValues[3]
                    if (current?.code != code || current.name != name || current.text.isNotEmpty()) {
                        current = SourceStyle(code, name).also(category.styles::add)
                    }
                }

                !appendix && prefix.isEmpty() && category != null && variant != null &&
                    (
                        (category.number == 21 && variant.groupValues[1] == "Specialty IPA") ||
                            (category.number == 27 && variant.groupValues[1] == "Historical Beer")
                    ) -> {
                    val name = variant.groupValues[2]
                    val prefixCode = if (category.number == 21) "B" else ""
                    val code = (prefixCode + name.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }).take(16)
                    current = SourceStyle(code, name).also(category.styles::add)
                }

                else -> {
                    current?.text?.add(line)
                }
            }
        }
        require(categories.firstOrNull()?.number == 1 && categories.all { it.styles.isNotEmpty() })
        require(categories.size >= if (beverage == BeverageType.BEER) 30 else 2)
        return StyleVersionWrite(
            label = edition,
            categories =
                categories.map { (number, name, styles) ->
                    StyleCategoryData(
                        number = number,
                        name = name,
                        styles =
                            styles.map { (val code, val name1 = name, val text1 = text) ->
                                BjcpStyleBlockParser.parse(code, name1, text1)
                            },
                    )
                },
        )
    }
}
