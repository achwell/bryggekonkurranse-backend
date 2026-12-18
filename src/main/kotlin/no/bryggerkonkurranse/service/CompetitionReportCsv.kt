package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import org.springframework.stereotype.Component
import java.util.Locale

@Component
class CompetitionReportCsv(
    private val messages: Messages,
) {
    fun render(
        report: CompetitionReportData,
        locale: Locale = Locale.forLanguageTag("nb"),
    ): ByteArray {
        fun text(key: String) = messages.text(locale, key)

        fun csv(value: String) = "\"${value.replace("\"", "\"\"")}\""
        val lines =
            mutableListOf(
                listOf(
                    "backendReportCsvRank",
                    "backendReportCsvBeer",
                    "backendReportCsvBrewery",
                    "backendReportStyle",
                    "backendReportScore",
                    "backendReportCsvRound",
                    "backendReportReviews",
                    "backendReportCsvFeedback",
                ).joinToString(";") { text(it) },
            )
        report.results.results.forEach { (val entryId, val rank, val name, val style, val averageScore, val breweryName) ->
            val columns =
                listOf(
                    rank.toString(),
                    name,
                    breweryName.orEmpty(),
                    "${style.categoryNumber}${style.code} ${style.name}",
                    "%.2f".format(locale, averageScore),
                )
            val reviews = report.reviews[entryId.toString()].orEmpty()
            if (reviews.isEmpty()) {
                lines += (columns + listOf("", "", "")).joinToString(";") { csv(it) }
            } else {
                reviews.forEach { (val round, val score, val feedback) ->
                    lines += (columns + listOf(round, score.toString(), feedback)).joinToString(";") { csv(it) }
                }
            }
        }
        return ("\uFEFF" + lines.joinToString("\r\n")).toByteArray(Charsets.UTF_8)
    }
}
