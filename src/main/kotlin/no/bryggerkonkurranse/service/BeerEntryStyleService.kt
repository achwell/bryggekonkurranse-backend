package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.mapper.toModel
import no.bryggerkonkurranse.model.EntryFieldOptions
import no.bryggerkonkurranse.model.EntryStyleOption
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.repository.EntryStyleRepository
import no.bryggerkonkurranse.repository.StyleGuidelineRepository
import no.bryggerkonkurranse.repository.StyleGuidelineSettingsRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class BeerEntryStyleService(
    private val guidelines: StyleGuidelineRepository,
    private val guidelineSettings: StyleGuidelineSettingsRepository,
    private val styles: EntryStyleRepository,
) {
    fun listStyles(competition: Competition): List<EntryStyleOption> {
        val versions = versionIds(competition)
        if (versions.isEmpty()) return emptyList()
        return styles
            .listForVersions(versions, guidelineSettings.defaultGuidelineId())
            .filter { (val versionId, val categoryNumber) -> competition.allowsCategory(versionId, categoryNumber) }
    }

    fun fieldOptions(
        competition: Competition,
        styleId: UUID,
        existingStyle: BeerStyle?,
    ): EntryFieldOptions {
        val style = existingStyle?.takeIf { it.id == styleId } ?: resolveStyle(competition = competition, styleId = styleId)
        val fields = style.entryFields
        val versionId = checkNotNull(style.category.version.id)
        val choices = if (fields.any { it.type == StyleEntryFieldType.BASE_STYLE }) styles.baseStyles(versionId) else emptyList()
        return EntryFieldOptions(fields = fields.map { it.toModel() }, baseStyles = choices)
    }

    fun resolveStyle(
        competition: Competition,
        styleId: UUID,
        lock: Boolean = false,
    ): BeerStyle {
        if (lock) lockStyle(styleId)
        val style = styles.findStyleById(styleId)
        if (style == null || style.category.version.id !in versionIds(competition) ||
            !competition.allowsCategory(checkNotNull(style.category.version.id), style.category.number)
        ) {
            throw ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, backendText("backendChooseCompetitionStyle"))
        }
        return style
    }

    fun lockStyle(styleId: UUID) {
        guidelines.lockByStyleId(styleId)
    }

    private fun versionIds(competition: Competition): Set<UUID> = competition.styleVersions.map { checkNotNull(it.id) }.toSet()

    private fun Competition.allowsCategory(
        versionId: UUID,
        categoryNumber: Int,
    ): Boolean {
        val allowed = styleCategories.filter { it.versionId == versionId }
        return allowed.isEmpty() || allowed.any { it.categoryNumber == categoryNumber }
    }
}
