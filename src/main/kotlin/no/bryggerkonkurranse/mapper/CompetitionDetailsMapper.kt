package no.bryggerkonkurranse.mapper

import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.model.CompetitionStyleVersion
import no.bryggerkonkurranse.model.JudgingStage
import java.util.UUID

internal fun Competition.toDetails(
    defaultId: UUID?,
    hasEntries: Boolean,
    hasJudgingBeenDone: Boolean,
    readyForJudging: Boolean,
) = CompetitionDetails(
    organizationId = organization?.id,
    openToAllBrewers = openToAllBrewers,
    id = checkNotNull(id),
    organizerId = organizer?.id,
    name = name,
    eventDate = eventDate,
    description = description,
    styleVersions =
        styleVersions
            .map { version ->
                val versionId = checkNotNull(version.id)
                val categories = styleCategories.filter { it.versionId == versionId }.map { it.categoryNumber }.sorted()
                CompetitionStyleVersion(
                    guidelineId = checkNotNull(version.guideline.id),
                    guidelineName = version.guideline.name,
                    versionId = versionId,
                    versionLabel = version.label,
                    categoryNumbers = categories,
                )
            }.sortedWith(compareBy({ it.guidelineId != defaultId }, { it.guidelineName })),
    coOrganizerIds = coOrganizers.map { checkNotNull(it.id) }.sorted(),
    judgingStages = stages(),
    preliminaryAdvances = advances(JudgingStage.PRELIMINARY),
    categoryFinalAdvances = advances(JudgingStage.CATEGORY_FINAL),
    registrationDeadline = registrationDeadline,
    shareCategoryReviews = shareCategoryReviews,
    showJudgeNames = showJudgeNames,
    status = status,
    hasEntries = hasEntries,
    hasJudgingBeenDone = hasJudgingBeenDone,
    readyForJudging = readyForJudging,
)
