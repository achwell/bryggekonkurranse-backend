package no.bryggerkonkurranse.util

import no.bryggerkonkurranse.configuration.backendText
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.LocalDate

fun requireOpenRegistration(
    deadline: LocalDate?,
    clock: Clock,
) {
    if (deadline != null && LocalDate.now(clock).isAfter(deadline)) {
        throw ResponseStatusException(HttpStatus.CONFLICT, backendText("backendRegistrationDeadlinePassed"))
    }
}
