package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.StyleVitalsData

internal object NorbryggVitalsParser {
    fun parse(line: String): StyleVitalsData? {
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
        val [ogMin, ogMax] = range(0)
        val [fgMin, fgMax] = range(1)
        val [abvMin, abvMax] = range(2)
        val [ibuMin, ibuMax] = range(3)
        val [ebcMin, ebcMax] = range(4)

        fun gravity(value: Double?) = value?.let { if (it >= 100) it else it * 1000 }
        return StyleVitalsData(
            ogMin = gravity(ogMin),
            ogMax = gravity(ogMax),
            fgMin = gravity(fgMin),
            fgMax = gravity(fgMax),
            abvMin = abvMin,
            abvMax = abvMax,
            ibuMin = ibuMin,
            ibuMax = ibuMax,
            ebcMin = ebcMin,
            ebcMax = ebcMax,
        )
    }
}
