package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.CompetitionStyleCategory
import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import no.bryggerkonkurranse.model.CompetitionCategorySelection
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import no.bryggerkonkurranse.repository.StyleGuidelineVersionRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class CompetitionStyleSelectionService(
    private val guidelineSettings: StyleGuidelineSettingsRepository,
    private val versions: StyleGuidelineVersionRepository,
) {
    fun defaultVersion(): StyleGuidelineVersion? {
        val guidelineId = guidelineSettings.defaultGuidelineId() ?: return null
        val versionId = guidelineSettings.defaultVersionId(guidelineId)
        return versionId?.let { versions.findByGuidelineIdAndId(guidelineId, it) }
            ?: versions.findFirstByGuidelineIdOrderByLabelDesc(guidelineId)
    }

    fun selectedVersions(versionIds: List<UUID>): List<StyleGuidelineVersion> {
        val ids = versionIds.toSet()
        if (ids.size != versionIds.size) throw badRequest("backendVersionsUnique")
        val selected = versions.findAllById(ids)
        if (selected.size != ids.size) throw badRequest("backendSelectedVersionMissing")
        if (selected.distinctBy { it.guideline.id }.size != selected.size) throw badRequest("backendOneVersionPerGuideline")
        return selected
    }

    fun categoryRestrictions(
        selections: List<CompetitionCategorySelection>,
        versions: List<StyleGuidelineVersion>,
    ): Set<CompetitionStyleCategory> {
        if (selections.distinctBy { it.versionId }.size != selections.size) invalidCategories()
        val versionsById = versions.associateBy { it.id }
        return selections
            .flatMap { (val versionId, val categoryNumbers) ->
                val version = versionsById[versionId] ?: invalidCategories()
                val numbers = categoryNumbers.toSet()
                if (numbers.isEmpty() || numbers.size != categoryNumbers.size ||
                    !version.categories.map { it.number }.containsAll(numbers)
                ) {
                    invalidCategories()
                }
                numbers.map { number -> CompetitionStyleCategory(versionId = versionId, categoryNumber = number) }
            }.toSet()
    }

    private fun badRequest(key: String): Nothing = throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText(key))

    private fun invalidCategories(): Nothing =
        throw ResponseStatusException(HttpStatus.BAD_REQUEST, backendText("backendInvalidCompetitionCategories"))
}
