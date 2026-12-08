package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.StyleVitalsData
import kotlin.math.roundToInt

internal fun String.pdfParagraph(): String =
    replace(Regex("(?<=\\w)-\\s*\\n\\s*(?=\\p{Ll})"), "-")
        .replace(Regex("\\s+"), " ")
        .trim()

internal fun String.pdfRange(
    prefix: String,
    number: String = """\d+(?:\.\d+)?""",
): Pair<Double?, Double?> {
    val match = Regex("""(?:$prefix)\s*($number)\s*%?\s*(?:[-–—]\s*($number))?""", RegexOption.IGNORE_CASE).find(this)
    val min = match?.groupValues?.get(1)?.toDoubleOrNull()
    return min to (match?.groupValues?.get(2)?.toDoubleOrNull() ?: min)
}

internal fun vitals(
    og: Pair<Double?, Double?>,
    fg: Pair<Double?, Double?>,
    abv: Pair<Double?, Double?>,
    ibu: Pair<Double?, Double?>,
    ebc: Pair<Double?, Double?>,
) = StyleVitalsData(
    og.first?.gravityPoints(),
    og.second?.gravityPoints(),
    fg.first?.gravityPoints(),
    fg.second?.gravityPoints(),
    abv.first,
    abv.second,
    ibu.first,
    ibu.second,
    ebc.first,
    ebc.second,
).takeIf { it != StyleVitalsData() }

private fun Double.gravityPoints() = if (this < 2) (this * 1000).roundToInt().toDouble() else this

internal fun Pair<Double?, Double?>.toEbc() =
    first?.let { (it * 1970).roundToInt() / 1000.0 } to second?.let { (it * 1970).roundToInt() / 1000.0 }
