package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.BeerEntryStyle
import no.bryggerkonkurranse.model.PublishedCompetitionResults
import no.bryggerkonkurranse.model.RankedBeerResult
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale
import java.util.UUID

class CompetitionReportPdfTest {
    @Test
    fun `each round score and feedback appears in both PDF and CSV reports`() {
        val style = BeerEntryStyle(UUID.randomUUID(), UUID.randomUUID(), "BJCP", "2025", 1, "Ale", "A", "Blonde Ale")
        val entryId = UUID.randomUUID()
        val result = RankedBeerResult(entryId, 1, "Sommerøl", style, 40.0, 2, null, "Bryggeri")
        val results = PublishedCompetitionResults(null, listOf(result), 0)
        val reviews =
            mapOf(
                entryId.toString() to
                    listOf(
                        CompetitionReportReview("Innledende runde", 38, "Ren aroma"),
                        CompetitionReportReview("Finale", 42, "God balanse"),
                    ),
            )
        val data = CompetitionReportData("Testkonkurranse", results, reviews)
        val locale = Locale.forLanguageTag("nb")

        val pdfBytes = CompetitionReportPdf().render(data.name, data.results, data.reviews, locale)
        Loader.loadPDF(pdfBytes).use { pdf ->
            val text = PDFTextStripper().getText(pdf)
            listOf("Innledende runde", "38 poeng", "Ren aroma", "Finale", "42 poeng", "God balanse").forEach { value ->
                assertTrue(text.contains(value), "PDF should contain '$value'; extracted text: $text")
            }
        }

        val csv = CompetitionReportCsv(no.bryggerkonkurranse.configuration.Messages()).render(data, locale).toString(Charsets.UTF_8)
        listOf("Innledende runde", "38", "Ren aroma", "Finale", "42", "God balanse").forEach { value ->
            assertTrue(csv.contains(value), "CSV should contain '$value'; content: $csv")
        }
    }

    @Test
    fun `generated competition report opens and contains result data`() {
        val style = BeerEntryStyle(UUID.randomUUID(), UUID.randomUUID(), "BJCP", "2025", 1, "Ale", "A", "Blonde Ale")
        val results =
            PublishedCompetitionResults(
                null,
                listOf(RankedBeerResult(UUID.randomUUID(), 1, "Sommerøl", style, 42.5, 3, null, "Bryggeri")),
                0,
            )
        val bytes = CompetitionReportPdf().render("Testkonkurranse", results, emptyMap(), Locale.forLanguageTag("nb"))
        Loader.loadPDF(bytes).use { pdf ->
            assertEquals(1, pdf.numberOfPages)
            assertEquals("Konkurranserapport – Testkonkurranse", pdf.documentInformation.title)
            val text = PDFTextStripper().getText(pdf)
            listOf("Testkonkurranse", "Sommerøl", "Bryggeri", "1A Blonde Ale", "42,50", "3").forEach {
                assertTrue(text.contains(it), "PDF should contain '$it'; extracted text: $text")
            }
        }
    }

    @Test
    fun `large competition report spans pages and retains final results`() {
        val style = BeerEntryStyle(UUID.randomUUID(), UUID.randomUUID(), "BJCP", "2025", 1, "Ale", "A", "Blonde Ale")
        val results =
            PublishedCompetitionResults(
                null,
                (1..120).map { rank ->
                    RankedBeerResult(UUID.randomUUID(), rank, "Sommerøl $rank", style, 42.5, 3, null, "Bryggeri $rank")
                },
                0,
            )
        val bytes = CompetitionReportPdf().render("Stor konkurranse", results, emptyMap(), Locale.forLanguageTag("nb"))
        Loader.loadPDF(bytes).use { pdf ->
            assertTrue(pdf.numberOfPages > 1, "Expected the report to span multiple pages")
            val text = PDFTextStripper().getText(pdf)
            assertTrue(text.contains("Sommerøl 120"), "Final result should be present on a later page")
            assertTrue(text.contains("Bryggeri 120"), "Final brewery should be present on a later page")
        }
    }

    @Test
    fun `large multi page reports retain every beer round score and feedback`() {
        val style = BeerEntryStyle(UUID.randomUUID(), UUID.randomUUID(), "BJCP", "2025", 1, "Ale", "A", "Blonde Ale")
        val resultRows = mutableListOf<RankedBeerResult>()
        val allReviews = mutableMapOf<String, List<CompetitionReportReview>>()
        repeat(80) { index ->
            val id = UUID.randomUUID()
            resultRows += RankedBeerResult(id, index + 1, "Beer ${index + 1}", style, 40.0, 2, null, "Brewery ${index + 1}")
            allReviews[id.toString()] =
                listOf(
                    CompetitionReportReview("Round one", 30 + index % 10, "Feedback one for beer ${index + 1}"),
                    CompetitionReportReview("Final round", 40 + index % 10, "Feedback final for beer ${index + 1}"),
                )
        }
        val results = PublishedCompetitionResults(null, resultRows, 0)
        val report = CompetitionReportData("Large competition", results, allReviews)
        val pdfText =
            Loader.loadPDF(CompetitionReportPdf().render(report.name, results, allReviews, Locale.ENGLISH)).use { pdf ->
                assertTrue(pdf.numberOfPages > 1)
                PDFTextStripper().getText(pdf)
            }
        val csv =
            CompetitionReportCsv(no.bryggerkonkurranse.configuration.Messages()).render(report, Locale.ENGLISH).toString(Charsets.UTF_8)
        repeat(80) { index ->
            val beerNumber = index + 1
            listOf(
                "Round one",
                "${30 + index % 10}",
                "Feedback one for beer $beerNumber",
                "Final round",
                "${40 + index % 10}",
                "Feedback final for beer $beerNumber",
            ).forEach { value ->
                assertTrue(pdfText.contains(value), "PDF should contain '$value' for beer $beerNumber")
                assertTrue(csv.contains(value), "CSV should contain '$value' for beer $beerNumber")
            }
        }
    }
}
