package no.bryggerkonkurranse.service

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.ConnectionCallback
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.sql.Connection

@Component
class DemoDataResetJob(
    private val jdbc: JdbcTemplate,
    @Value("\${app.demo-data-reset.enabled:false}") private val enabled: Boolean,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** Demo fixture reset is opt-in and should only be enabled on an isolated demo database. */
    @Scheduled(cron = "\${app.demo-data-reset.cron:-}", zone = "Europe/Oslo")
    fun resetDemoData() {
        if (!enabled) {
            logger.info("Demo-data-reset er deaktivert; ingen data ble endret.")
            return
        }

        val reset = jdbc.execute(ConnectionCallback { connection -> resetWithDatabaseLock(connection) })
        if (reset) logger.info("Demo-dataene ble tilbakestilt fra grunnoppsettet.")
    }

    private fun resetWithDatabaseLock(connection: Connection): Boolean {
        if (!acquireLock(connection)) {
            logger.info("En annen backend-instans har allerede demo-reset-låsen; reset hoppes over.")
            return false
        }
        try {
            if (!demoOrganizationExists(connection)) {
                logger.info("Demo-data finnes ikke i denne databasen; ukentlig reset hoppes over.")
                return false
            }
            if (hasReferencesOutsideDemoOrganization(connection)) {
                logger.warn("Demo-fixturebrukere er knyttet til data utenfor demo-organisasjonen; reset hoppes over.")
                return false
            }

            val demoOrganizationId = DemoTenantBoundary.DEMO_ORGANIZATION_ID_TEXT
            connection.update(
                "DELETE FROM beer_entries WHERE competition_id IN (SELECT id FROM competitions WHERE organization_id = ?)",
                demoOrganizationId,
            )
            connection.update("DELETE FROM competitions WHERE organization_id = ?", demoOrganizationId)
            connection.update(
                "DELETE FROM local_accounts WHERE user_id LIKE ?",
                "${DemoTenantBoundary.DEMO_FIXTURE_USER_ID_PREFIX}%",
            )
            connection.update(
                "DELETE FROM app_users WHERE id LIKE ?",
                "${DemoTenantBoundary.DEMO_FIXTURE_USER_ID_PREFIX}%",
            )
            connection.update("DELETE FROM organizations WHERE id = ?", demoOrganizationId)
            ResourceDatabasePopulator(ClassPathResource("db/changelog/999-local-demo.sql")).populate(connection)
            return true
        } finally {
            releaseLock(connection)
        }
    }

    private fun acquireLock(connection: Connection): Boolean =
        connection.prepareStatement("SELECT GET_LOCK(?, 0)").use { statement ->
            statement.setString(1, DemoTenantBoundary.DEMO_RESET_LOCK_NAME)
            statement.executeQuery().use { result -> result.next() && result.getInt(1) == 1 && !result.wasNull() }
        }

    private fun releaseLock(connection: Connection) {
        runCatching {
            connection.prepareStatement("SELECT RELEASE_LOCK(?)").use { statement ->
                statement.setString(1, DemoTenantBoundary.DEMO_RESET_LOCK_NAME)
                statement.executeQuery().use { it.next() }
            }
        }.onFailure { logger.warn("Kunne ikke frigjøre demo-reset-låsen; JDBC-forbindelsen lukkes.", it) }
    }

    private fun demoOrganizationExists(connection: Connection): Boolean =
        connection.queryInt(
            "SELECT COUNT(*) FROM organizations WHERE id = ?",
            DemoTenantBoundary.DEMO_ORGANIZATION_ID_TEXT,
        ) > 0

    private fun hasReferencesOutsideDemoOrganization(connection: Connection): Boolean {
        val fixtureUsers = "${DemoTenantBoundary.DEMO_FIXTURE_USER_ID_PREFIX}%"
        val demoOrganizationId = DemoTenantBoundary.DEMO_ORGANIZATION_ID_TEXT
        return connection.queryInt(
            "SELECT COUNT(*) FROM organization_memberships WHERE user_id LIKE ? AND organization_id <> ?",
            fixtureUsers,
            demoOrganizationId,
        ) > 0 || connection.queryInt(
            "SELECT COUNT(*) FROM competitions WHERE organizer_id LIKE ? AND (organization_id IS NULL OR organization_id <> ?)",
            fixtureUsers,
            demoOrganizationId,
        ) > 0 || connection.queryInt(
            "SELECT COUNT(*) FROM competition_organizers co JOIN competitions c ON c.id = co.competition_id WHERE co.user_id LIKE ? AND (c.organization_id IS NULL OR c.organization_id <> ?)",
            fixtureUsers,
            demoOrganizationId,
        ) > 0 || connection.queryInt(
            "SELECT COUNT(*) FROM beer_entries e JOIN competitions c ON c.id = e.competition_id WHERE e.brewer_id LIKE ? AND (c.organization_id IS NULL OR c.organization_id <> ?)",
            fixtureUsers,
            demoOrganizationId,
        ) > 0 || connection.queryInt(
            "SELECT COUNT(*) FROM judging_site_judges sj JOIN judging_sites s ON s.id = sj.site_id JOIN competitions c ON c.id = s.competition_id WHERE sj.judge_id LIKE ? AND (c.organization_id IS NULL OR c.organization_id <> ?)",
            fixtureUsers,
            demoOrganizationId,
        ) > 0 || connection.queryInt(
            "SELECT COUNT(*) FROM judging_panel_members pm JOIN judging_panels p ON p.id = pm.panel_id JOIN competitions c ON c.id = p.competition_id WHERE pm.judge_id LIKE ? AND (c.organization_id IS NULL OR c.organization_id <> ?)",
            fixtureUsers,
            demoOrganizationId,
        ) > 0 || connection.queryInt(
            "SELECT COUNT(*) FROM judging_round_panel_members rpm JOIN judging_rounds r ON r.id = rpm.round_id JOIN competitions c ON c.id = r.competition_id WHERE rpm.judge_id LIKE ? AND (c.organization_id IS NULL OR c.organization_id <> ?)",
            fixtureUsers,
            demoOrganizationId,
        ) > 0 || connection.queryInt(
            "SELECT COUNT(*) FROM competition_judge_numbers n JOIN competitions c ON c.id = n.competition_id WHERE n.judge_id LIKE ? AND (c.organization_id IS NULL OR c.organization_id <> ?)",
            fixtureUsers,
            demoOrganizationId,
        ) > 0 || connection.queryInt(
            "SELECT COUNT(*) FROM judging_assignments a JOIN beer_entries e ON e.id = a.entry_id JOIN competitions c ON c.id = e.competition_id WHERE a.judge_id LIKE ? AND (c.organization_id IS NULL OR c.organization_id <> ?)",
            fixtureUsers,
            demoOrganizationId,
        ) > 0
    }

    private fun Connection.update(
        sql: String,
        value: String,
    ): Int =
        prepareStatement(sql).use { statement ->
            statement.setString(1, value)
            statement.executeUpdate()
        }

    private fun Connection.update(
        sql: String,
        first: String,
        second: String,
    ): Int =
        prepareStatement(sql).use { statement ->
            statement.setString(1, first)
            statement.setString(2, second)
            statement.executeUpdate()
        }

    private fun Connection.queryInt(
        sql: String,
        vararg values: String,
    ): Int =
        prepareStatement(sql).use { statement ->
            values.forEachIndexed { index, value -> statement.setString(index + 1, value) }
            statement.executeQuery().use { result ->
                if (result.next()) result.getInt(1) else 0
            }
        }
}
