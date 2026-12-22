package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.configuration.backendText
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

internal fun deleteUnusedStyleVersion(delete: () -> Unit) {
    try {
        delete()
    } catch (exception: DataIntegrityViolationException) {
        throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendVersionUsedByCompetition"), exception)
    }
}
