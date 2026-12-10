package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import org.springframework.stereotype.Component
import java.util.Locale

@Component
class CompetitionReportCsv(private val messages: Messages) {
    fun render(report: CompetitionReportData, locale: Locale = Locale.forLanguageTag("nb")): ByteArray {
        fun text(key: String) = messages.text(locale, key)
        fun csv(value: String) = "\"${value.replace("\"", "\"\"")}\""
        val lines = mutableListOf(listOf("backendReportCsvRank", "backendReportCsvBeer", "backendReportCsvBrewery", "backendReportStyle", "backendReportScore", "backendReportCsvRound", "backendReportReviews", "backendReportCsvFeedback").joinToString(";") { text(it) })
        report.results.results.forEach { row ->
            val columns = listOf(row.rank.toString(), row.name, row.breweryName.orEmpty(), "${row.style.categoryNumber}${row.style.code} ${row.style.name}", "%.2f".format(locale, row.averageScore))
            val reviews = report.reviews[row.entryId.toString()].orEmpty()
            if (reviews.isEmpty()) lines += (columns + listOf("", "", "")).joinToString(";") { csv(it) }
            else reviews.forEach { review -> lines += (columns + listOf(review.round, review.score.toString(), review.feedback)).joinToString(";") { csv(it) } }
        }
        return ("\uFEFF" + lines.joinToString("\r\n")).toByteArray(Charsets.UTF_8)
    }
}
