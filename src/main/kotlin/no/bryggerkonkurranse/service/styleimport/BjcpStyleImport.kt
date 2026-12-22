package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.StyleVersionWrite

private val editionHeading = Regex("""(?m)^BJCP (\d{4}) (Beer|Mead|Cider)\s*$""")

internal fun bjcp(
    text: String,
    beverage: BeverageType,
    requestedEdition: String?,
): StyleVersionWrite {
    val editions = editionHeading.findAll(text).toList()
    val [index, edition] =
        editions
            .withIndex()
            .filter { [_, match] ->
                match.groupValues[2].equals(beverage.name, ignoreCase = true) &&
                    (requestedEdition == null || match.groupValues[1] == requestedEdition)
            }.maxByOrNull { [_, match] -> match.groupValues[1] }
            ?: throw IllegalArgumentException("Missing BJCP edition")
    return BjcpStyleCatalogParser.parse(
        text = text.substring(edition.range.last + 1, editions.getOrNull(index + 1)?.range?.first ?: text.length),
        beverage = beverage,
        edition = edition.groupValues[1],
    )
}
