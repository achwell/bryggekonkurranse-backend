package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleImportChoice
import no.bryggerkonkurranse.model.StyleImportConflict

internal class StyleImportConflictResolver(
    private val style: BeerStyleData,
    private val category: Int,
    private val conflicts: MutableList<StyleImportConflict>,
    private val choices: Map<String, StyleImportChoice>,
) {
    // Prefer fresh imported text unless a local edit needs to be kept or reviewed.
    fun text(
        field: String,
        storedSource: String?,
        parsedSource: String?,
        local: String?,
        fresh: String?,
    ): String? {
        if (equivalent(local, storedSource)) return fresh
        if (equivalent(local, fresh) || equivalent(fresh, parsedSource)) return local
        return resolve(field, parsedSource, local, fresh) { it }
    }

    fun range(
        field: String,
        stored: Pair<Double?, Double?>,
        parsed: Pair<Double?, Double?>,
        local: Pair<Double?, Double?>,
        fresh: Pair<Double?, Double?>,
    ): Pair<Double?, Double?> {
        val localMinimumChanged = local.first != stored.first
        val localMaximumChanged = local.second != stored.second
        val freshMinimumChanged = fresh.first != parsed.first
        val freshMaximumChanged = fresh.second != parsed.second
        val mergedMinimum = if (localMinimumChanged) local.first else fresh.first
        val mergedMaximum = if (localMaximumChanged) local.second else fresh.second
        val hasConflictingChanges =
            (localMinimumChanged && freshMinimumChanged && local.first != fresh.first) ||
                (localMaximumChanged && freshMaximumChanged && local.second != fresh.second)
        if (!hasConflictingChanges && (mergedMinimum == null || mergedMaximum == null || mergedMinimum <= mergedMaximum)) {
            return mergedMinimum to mergedMaximum
        }
        return resolve(field, parsed, local, fresh) { [minimum, maximum] ->
            if (minimum == null && maximum == null) null else "${minimum ?: "–"} – ${maximum ?: "–"}"
        }
    }

    private fun <T> resolve(
        field: String,
        source: T,
        local: T,
        fresh: T,
        display: (T) -> String?,
    ): T {
        val key = "$category:${style.code}:$field"
        conflicts +=
            StyleImportConflict(
                key = key,
                categoryNumber = category,
                styleCode = style.code,
                styleName = style.name,
                field = field,
                source = display(source),
                local = display(local),
                incoming = display(fresh),
            )
        return if (choices[key] == StyleImportChoice.LOCAL) local else fresh
    }

    private fun equivalent(
        first: String?,
        second: String?,
    ): Boolean = first.orEmpty().filterNot(Char::isWhitespace) == second.orEmpty().filterNot(Char::isWhitespace)
}
