package no.bryggerkonkurranse.configuration

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.annotation.Profile
import org.springframework.context.event.EventListener
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component

@Component
@Profile("local")
class LocalStartupStatus(
    private val jdbc: JdbcTemplate,
    @param:Value($$"${spring.liquibase.drop-first:false}") private val dropFirst: Boolean,
) {
    @EventListener(ApplicationReadyEvent::class)
    fun logStatus() {
        val published =
            jdbc.queryForObject(
                """
                SELECT EXISTS (
                    SELECT 1 FROM competition_result_publications p
                    JOIN competitions c ON c.id = p.competition_id
                    WHERE c.name LIKE 'Bryggetest%'
                )
                """.trimIndent(),
                Boolean::class.javaObjectType,
            ) == true
        if (!published) {
            logger.warn("Lokal oppstart fullført. Fant ingen publiserte resultater for Bryggetest.")
        } else if (dropFirst) {
            logger.info("Lokal oppstart fullført. Databasen er nullstilt og Bryggetest er publisert.")
        } else {
            logger.info("Lokal oppstart fullført. Bryggetest er publisert.")
        }
    }

    private val logger = LoggerFactory.getLogger(javaClass)
}
