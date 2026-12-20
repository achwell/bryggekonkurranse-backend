package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import no.bryggerkonkurranse.model.StyleCategoryData
import no.bryggerkonkurranse.model.StyleVersionWrite
import no.bryggerkonkurranse.model.StyleVitalsData
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.server.ResponseStatusException

@Component
class StyleGuidelineVersionValidator {
    fun validate(body: StyleVersionWrite): List<StyleCategoryData> {
        val categories = body.categories
        if (categories.distinctBy { it.number }.size != categories.size) {
            throw invalid(backendText("backendCategoryNumbersUnique"))
        }
        categories.forEach { (val number, val styles) ->
            if (styles.distinctBy { it.code }.size != styles.size) {
                throw invalid(backendText("backendStyleCodesUnique"))
            }
            styles.forEach { (val code, val vitals, val entryFields) ->
                if (entryFields.distinctBy { it.id }.size != entryFields.size) {
                    throw invalid(backendText("backendEntryFieldIdsUnique"))
                }
                if (vitals?.hasReversedRange() == true) {
                    throw invalid(backendText("backendStyleRangeInvalid", "style" to "$number$code"))
                }
            }
        }
        return categories
    }

    private fun StyleVitalsData.hasReversedRange(): Boolean =
        listOf(ogMin to ogMax, fgMin to fgMax, abvMin to abvMax, ibuMin to ibuMax, ebcMin to ebcMax)
            .any { [min, max] -> min != null && max != null && min > max }

    private fun invalid(message: String) = ResponseStatusException(HttpStatus.BAD_REQUEST, message)
}
