package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.entity.RecordedEntryField
import no.bryggerkonkurranse.model.StyleEntryFieldType
import no.bryggerkonkurranse.repository.EntryStyleRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

@Service
class BeerEntrySubmissionService(
    private val styles: EntryStyleRepository,
) {
    fun recordFields(
        style: BeerStyle,
        submitted: Map<UUID, String?>,
    ): List<RecordedEntryField> {
        val styleId = checkNotNull(style.id)
        val fields = style.entryFields.toList()
        if (!fields.map { it.id }.toSet().containsAll(submitted.keys)) {
            throw invalidFields(backendText("backendEntryFieldsWrongStyle"))
        }
        val guidelineId = style.category.version.guideline.id
        return fields.map { (val id1 = id, val label, val type, val required) ->
            val value = submitted[id1]?.trim()?.takeIf { it.isNotEmpty() }
            if (value == null && required) throw invalidFields(backendText("backendEntryFieldRequired", "field" to label))
            if (value != null && value.length > 4000) throw invalidFields(backendText("backendEntryFieldTooLong", "field" to label))
            if (value == null || type == StyleEntryFieldType.TEXT) {
                RecordedEntryField(styleId = styleId, fieldId = id1, value = value)
            } else {
                val baseStyleId =
                    runCatching { UUID.fromString(value) }
                        .getOrNull()
                        ?.takeIf { it.toString().equals(value, ignoreCase = true) }
                        ?: throw invalidFields(backendText("backendEntryFieldStyleInvalid", "field" to label))
                val baseStyle =
                    styles.findStyleById(baseStyleId)?.takeIf { it.category.version.guideline.id == guidelineId }
                        ?: throw invalidFields(backendText("backendEntryFieldStyleCollection", "field" to label))
                RecordedEntryField(styleId = styleId, fieldId = id1, value = null, baseStyle = baseStyle)
            }
        }
    }

    private fun invalidFields(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)
}
