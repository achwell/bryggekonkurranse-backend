package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.entity.PublishedReview
import no.bryggerkonkurranse.entity.RegisteredBeerStyle
import org.springframework.stereotype.Component
import java.util.Locale
import java.util.UUID

internal data class JudgeSheetGroup(
    val entryId: UUID,
    val style: RegisteredBeerStyle,
    val reviews: List<PublishedReview>,
    val showJudgeNames: Boolean = false,
)

@Component
class JudgeSheetPdf(
    private val norwegianPdf: NorwegianJudgeSheetPdf,
    private val englishPdf: EnglishJudgeSheetPdf,
) {
    internal fun render(
        competition: String,
        groups: List<JudgeSheetGroup>,
        locale: Locale,
    ): ByteArray = if (locale.language == "en") englishPdf.render(competition, groups, locale) else norwegianPdf.render(competition, groups)
}
