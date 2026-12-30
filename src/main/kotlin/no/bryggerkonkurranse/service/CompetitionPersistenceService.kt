package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.mapper.toDetails
import no.bryggerkonkurranse.model.CompetitionDetails
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingProgressRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException

@Service
class CompetitionPersistenceService(
    private val competitions: CompetitionRepository,
    private val entries: BeerEntryRepository,
    private val judgingProgress: JudgingProgressRepository,
    private val judgingSites: JudgingSiteCommandRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
) {
    fun save(competition: Competition): CompetitionDetails {
        val saved = persist(competition, syncSites = true)
        val id = checkNotNull(saved.id)
        return saved.toDetails(
            guidelineSettings.defaultGuidelineId(),
            entries.existsByCompetitionId(id),
            judgingProgress.hasJudgingBeenDone(id),
            judgingProgress.readyForJudging(id),
        )
    }

    fun persist(
        competition: Competition,
        syncSites: Boolean = false,
    ): Competition =
        try {
            competitions.saveAndFlush(competition).also { if (syncSites) judgingSites.syncSites(checkNotNull(it.id)) }
        } catch (exception: DataIntegrityViolationException) {
            throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendSelectedVersionsChanged"), exception)
        }
}
