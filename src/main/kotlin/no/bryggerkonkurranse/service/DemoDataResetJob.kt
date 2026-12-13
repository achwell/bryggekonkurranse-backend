package no.bryggerkonkurranse.service

import org.slf4j.LoggerFactory
import org.springframework.core.io.ClassPathResource
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import javax.sql.DataSource

@Component
class DemoDataResetJob(
    private val jdbc: JdbcTemplate,
    private val dataSource: DataSource,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    /** Reset the Demo tenant at 00:00 every Monday in Norwegian time, in any active profile. */
    @Scheduled(cron = "0 0 0 * * MON", zone = "Europe/Oslo")
    fun resetDemoData() {
        val demoOrganizationId = "00000000-0000-0000-0000-000000000001"
        val demoExists = jdbc.queryForObject("SELECT COUNT(*) FROM organizations WHERE id = ?", Int::class.java, demoOrganizationId) ?: 0
        if (demoExists == 0) {
            logger.info("Demo-data finnes ikke i denne databasen; ukentlig reset hoppes over.")
            return
        }
        jdbc.update(
            "DELETE FROM beer_entries WHERE competition_id IN (SELECT id FROM competitions WHERE organization_id = ?)",
            demoOrganizationId,
        )
        jdbc.update("DELETE FROM competitions WHERE organization_id = ?", demoOrganizationId)
        jdbc.update("DELETE FROM local_accounts WHERE user_id LIKE 'e1000000-0000-4000-8000-%'")
        jdbc.update("DELETE FROM app_users WHERE id LIKE 'e1000000-0000-4000-8000-%'")
        jdbc.update("DELETE FROM organizations WHERE id = ?", demoOrganizationId)

        ResourceDatabasePopulator(ClassPathResource("db/changelog/999-local-demo.sql")).execute(dataSource)
        logger.info("Demo-dataene ble tilbakestilt fra grunnoppsettet.")
    }
}
