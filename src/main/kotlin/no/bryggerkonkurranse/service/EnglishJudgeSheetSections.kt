package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.Messages
import no.bryggerkonkurranse.model.JudgeCriterion
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

internal class EnglishJudgeSheetSections(
    private val messages: Messages,
) {
    fun build(
        competition: String,
        entryId: UUID,
        style: no.bryggerkonkurranse.entity.RegisteredBeerStyle,
        review: no.bryggerkonkurranse.entity.PublishedReview,
        judgeLabel: String,
        locale: Locale,
    ): List<Pair<String, String>> {
        val code =
            entryId
                .toString()
                .replace("-", "")
                .take(12)
                .uppercase()
        val (assessment, date) = checkNotNull(review.sheet)
        val sections = mutableListOf<Pair<String, String>>()

        fun add(
            key: String,
            value: String?,
        ) {
            if (!value.isNullOrBlank()) sections.add(messages.text(locale, key) to value)
        }

        fun option(
            value: Enum<*>,
            vararg keys: String,
        ) = messages.text(locale, keys[value.ordinal])

        fun criterion(
            key: String,
            item: JudgeCriterion,
            maximum: Int,
        ) {
            add(key, "${checkNotNull(item.score).toInt()} / $maximum")
            add("feedback", item.description)
            add("reasonForDeduction", item.deduction)
        }

        add("competition", competition)
        sections.add(messages.text(locale, "sampleCode", mapOf("code" to code)) to "")
        add("competitionCategory", style.categoryName)
        val styleCode = if (style.code.matches(Regex("[MC]\\d+[A-Z]"))) style.code else "${style.categoryNumber}${style.code}"
        add("styleLabel", "$styleCode · ${style.name}")
        add("roundName", review.roundName)
        add("date", date.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")))
        add("judgeQualification", option(assessment.qualification, "norbrygg", "bjcp", "shbf", "other", "notCertified"))
        add("judge", judgeLabel)
        add("container", option(assessment.container, "glassBottle", "petBottle", "can"))
        add("fillLevel", option(assessment.fill, "lowLevel", "normal", "high", "filledToTheTop"))
        add("feedback", assessment.containerComment)
        criterion("aromaBouquet", assessment.aroma, 15)
        criterion("appearance", assessment.appearance, 5)
        add(
            "color",
            option(
                assessment.color,
                "paleStraw",
                "straw",
                "golden",
                "amber",
                "copper",
                "darkCopper",
                "reddishBrownBrown",
                "darkReddishBrownDarkBrown",
                "redBlackBrownBlack",
                "black",
                "pink",
                "red",
            ),
        )
        add("clarity", option(assessment.clarity, "clear", "slightHaze", "moderateHaze", "heavyHaze", "opaque"))
        add("particles", messages.text(locale, if (assessment.particles) "backendPdfYes" else "backendPdfNo"))
        criterion("flavor", assessment.flavor, 25)
        criterion("mouthfeel", assessment.mouthfeel, 5)
        add("body", option(assessment.body, "light", "medium", "full"))
        add("carbonation", option(assessment.carbonation, "flat", "lowLevel", "mediumLevel", "high", "overCarbonated"))
        add("feedback", review.feedback)
        sections.add(messages.text(locale, "totalScoreValue", mapOf("score" to review.score.toString(), "maximum" to "50")) to "")
        return sections
    }
}
