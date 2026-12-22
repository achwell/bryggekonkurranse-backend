package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportConflict

internal class StyleThreeWayMerge(
    private val incoming: BeerStyleData,
    private val previous: BeerStyleData,
    private val original: BeerStyleData,
    private val originalImport: BeerStyleData,
    private val category: Int,
    private val conflicts: MutableList<StyleImportConflict>,
    private val choices: Map<String, StyleImportChoice>,
) {
    private val conflictsResolver = StyleImportConflictResolver(incoming, category, conflicts, choices)

    fun merge(): BeerStyleData {
        val profile =
            StyleThreeWayStructuredFields.mergeProfile(
                original = original,
                originalImport = originalImport,
                previous = previous,
                incoming = incoming,
                choose = conflictsResolver::text,
            )
        val vitals =
            StyleThreeWayStructuredFields.mergeVitals(
                original = original,
                originalImport = originalImport,
                previous = previous,
                incoming = incoming,
                range = conflictsResolver::range,
            )
        return incoming.copy(
            notes = conflictsResolver.text("notes", original.notes, originalImport.notes, previous.notes, incoming.notes),
            updatedNotes =
                conflictsResolver.text(
                    "updatedNotes",
                    original.updatedNotes,
                    originalImport.updatedNotes,
                    previous.updatedNotes,
                    incoming.updatedNotes,
                ),
            profile = profile,
            vitals = vitals,
        )
    }

}
