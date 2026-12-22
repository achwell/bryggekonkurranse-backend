package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.repository.BeerEntryRepository
import java.util.UUID

internal fun BeerEntryRepository.entrantCategories(
    competitionId: UUID,
    brewerId: UUID,
): Set<JudgingCategory> =
    findUsedCategoriesByCompetitionAndBrewer(competitionId = competitionId, brewerId = brewerId)
        .map { (versionId, categoryNumber) -> JudgingCategory(versionId = versionId, number = categoryNumber) }
        .toSet()
