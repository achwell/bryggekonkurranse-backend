package no.bryggerkonkurranse

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import jakarta.servlet.Filter
import no.bryggerkonkurranse.configuration.LocalStartupStatus
import no.bryggerkonkurranse.entity.Competition
import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.model.CompetitionCategorySelection
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.CompetitionRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.service.CompetitionCreationService
import no.bryggerkonkurranse.service.CompetitionUpdateService
import no.bryggerkonkurranse.service.DemoDataResetJob
import no.bryggerkonkurranse.service.DemoTenantBoundary
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.LoggerFactory
import org.springframework.boot.SpringApplication
import org.springframework.boot.web.server.context.WebServerApplicationContext
import org.springframework.context.ApplicationContextInitializer
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.TransientDataAccessResourceException
import org.springframework.data.domain.PageRequest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpSession
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.ObjectMapper
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.io.path.readText

class BryggetestEndToEndIT {
    @TempDir
    lateinit var temp: Path

    @Test
    fun `demo reset restores the fixture in a non-local profile`() {
        withMariaDb { jdbcUrl, password ->
            startApplication(
                jdbcUrl,
                password,
                "test",
                "--spring.liquibase.change-log=classpath:db/changelog/db.changelog-local.json",
                "--app.demo-data-reset.enabled=true",
            ).use { context ->
                val jdbc = context.getBean(JdbcTemplate::class.java)
                val reset = context.getBean(DemoDataResetJob::class.java)
                val demoOrganizationId = "00000000-0000-0000-0000-000000000001"
                val fixtureUserId = "e1000000-0000-4000-8000-000000000001"
                assertEquals(
                    20,
                    jdbc.queryForObject("SELECT COUNT(*) FROM app_users WHERE email LIKE '%@bryggetest.example'", Int::class.java),
                )
                assertEquals(
                    2,
                    jdbc.queryForObject("SELECT COUNT(*) FROM competitions WHERE organization_id = ?", Int::class.java, demoOrganizationId),
                )

                jdbc.update("UPDATE organizations SET locked = TRUE WHERE id = ?", demoOrganizationId)
                jdbc.update("UPDATE app_users SET locked = TRUE WHERE id = ?", fixtureUserId)
                jdbc.update("UPDATE local_accounts SET reset_token_hash = 'invalid-token-hash' WHERE user_id = ?", fixtureUserId)
                jdbc
                    .update(
                        "INSERT INTO competitions (id, organization_id, name) VALUES (?, ?, 'Weekly reset should remove this')",
                        UUID.randomUUID().toString(),
                        demoOrganizationId,
                    )

                val schedule = DemoDataResetJob::class.java.getMethod("resetDemoData").getAnnotation(Scheduled::class.java)
                assertEquals("\${app.demo-data-reset.cron:-}", schedule.cron)
                assertEquals("Europe/Oslo", schedule.zone)

                DriverManager.getConnection(jdbcUrl, "root", password).use { lockConnection ->
                    lockConnection.prepareStatement("SELECT GET_LOCK(?, 0)").use { statement ->
                        statement.setString(1, "brygge-demo-data-reset")
                        statement.executeQuery().use { result ->
                            assertTrue(result.next())
                            assertEquals(1, result.getInt(1))
                        }
                    }
                    reset.resetDemoData()
                    assertEquals(
                        true,
                        jdbc.queryForObject("SELECT locked FROM organizations WHERE id = ?", Boolean::class.java, demoOrganizationId),
                    )
                    lockConnection.prepareStatement("SELECT RELEASE_LOCK(?)").use { statement ->
                        statement.setString(1, "brygge-demo-data-reset")
                        statement.executeQuery().use { it.next() }
                    }
                }

                val externalOrganizationId = UUID.randomUUID().toString()
                jdbc.update(
                    "INSERT INTO organizations (id, name, organization_number) VALUES (?, 'External organization', ?)",
                    externalOrganizationId,
                    (100_000_000L + (UUID.randomUUID().mostSignificantBits ushr 1) % 900_000_000L).toString(),
                )
                jdbc.update(
                    "INSERT INTO organization_memberships (id, organization_id, user_id, role) VALUES (?, ?, ?, 'ORGANIZER')",
                    UUID.randomUUID().toString(),
                    externalOrganizationId,
                    fixtureUserId,
                )
                reset.resetDemoData()
                assertEquals(
                    true,
                    jdbc.queryForObject("SELECT locked FROM organizations WHERE id = ?", Boolean::class.java, demoOrganizationId),
                )
                jdbc.update("DELETE FROM organization_memberships WHERE organization_id = ?", externalOrganizationId)
                jdbc.update("DELETE FROM organizations WHERE id = ?", externalOrganizationId)
                reset.resetDemoData()

                assertEquals(
                    false,
                    jdbc.queryForObject("SELECT locked FROM organizations WHERE id = ?", Boolean::class.java, demoOrganizationId),
                )
                assertEquals(false, jdbc.queryForObject("SELECT locked FROM app_users WHERE id = ?", Boolean::class.java, fixtureUserId))
                assertEquals(
                    null,
                    jdbc.queryForObject("SELECT reset_token_hash FROM local_accounts WHERE user_id = ?", String::class.java, fixtureUserId),
                )
                assertEquals(
                    2,
                    jdbc.queryForObject("SELECT COUNT(*) FROM competitions WHERE organization_id = ?", Int::class.java, demoOrganizationId),
                )
                assertEquals(
                    0,
                    jdbc
                        .queryForObject(
                            "SELECT COUNT(*) FROM competitions WHERE name = 'Weekly reset should remove this'",
                            Int::class.java,
                        ),
                )
            }
        }
    }

    @Test
    fun `demo reset is disabled by default for shared databases`() {
        withMariaDb { jdbcUrl, password ->
            startApplication(
                jdbcUrl,
                password,
                "test",
                "--spring.liquibase.change-log=classpath:db/changelog/db.changelog-local.json",
            ).use { context ->
                val jdbc = context.getBean(JdbcTemplate::class.java)
                val reset = context.getBean(DemoDataResetJob::class.java)
                val demoOrganizationId = "00000000-0000-0000-0000-000000000001"
                val markerName = "Reset must remain disabled in a shared database"
                jdbc.update("UPDATE organizations SET locked = TRUE WHERE id = ?", demoOrganizationId)
                jdbc.update(
                    "INSERT INTO competitions (id, organization_id, name) VALUES (?, ?, ?)",
                    UUID.randomUUID().toString(),
                    demoOrganizationId,
                    markerName,
                )

                reset.resetDemoData()

                assertEquals(
                    true,
                    jdbc.queryForObject("SELECT locked FROM organizations WHERE id = ?", Boolean::class.java, demoOrganizationId),
                )
                assertEquals(
                    1,
                    jdbc.queryForObject("SELECT COUNT(*) FROM competitions WHERE name = ?", Int::class.java, markerName),
                )
            }
        }
    }

    @Test
    fun `archive access query filters status lock and organization visibility in the database`() {
        withMariaDb { jdbcUrl, password ->
            startApplication(
                jdbcUrl,
                password,
                "test",
                "--spring.liquibase.change-log=classpath:db/changelog/db.changelog-local.json",
            ).use { context ->
                val competitions = context.getBean(CompetitionRepository::class.java)
                val organizations = context.getBean(OrganizationRepository::class.java)
                val organization = organizations.saveAndFlush(Organization("Archive query organization", uniqueOrganizationNumber()))
                val lockedOrganization =
                    organizations.saveAndFlush(Organization("Locked archive query organization", uniqueOrganizationNumber())).apply {
                        locked = true
                    }
                organizations.saveAndFlush(lockedOrganization)
                val matchingArchive =
                    competitions.saveAndFlush(
                        Competition(
                            organizer = null,
                            name = "Matching archived competition",
                            eventDate = null,
                            description = null,
                            status = CompetitionStatus.ARCHIVED,
                            organization = organization,
                        ),
                    )
                val lockedArchive =
                    competitions.saveAndFlush(
                        Competition(
                            organizer = null,
                            name = "Locked archived competition",
                            eventDate = null,
                            description = null,
                            status = CompetitionStatus.ARCHIVED,
                            organization = lockedOrganization,
                        ),
                    )
                val publicArchive =
                    competitions.saveAndFlush(
                        Competition(
                            organizer = null,
                            name = "Public archived competition",
                            eventDate = null,
                            description = null,
                            status = CompetitionStatus.ARCHIVED,
                            openToAllBrewers = true,
                        ),
                    )
                val activeCompetition =
                    competitions.saveAndFlush(
                        Competition(
                            organizer = null,
                            name = "Active competition",
                            eventDate = null,
                            description = null,
                            status = CompetitionStatus.JUDGING,
                            organization = organization,
                        ),
                    )
                val demoOrganizationId = DemoTenantBoundary.demoOrganizationId
                val demoOrganization = organizations.findById(demoOrganizationId).orElseThrow()
                val demoOpenCompetition =
                    competitions.saveAndFlush(
                        Competition(
                            organizer = null,
                            name = "Demo-only open archived competition",
                            eventDate = null,
                            description = null,
                            status = CompetitionStatus.REGISTRATION,
                            organization = demoOrganization,
                            openToAllBrewers = true,
                        ),
                    )
                val ordinaryPage =
                    competitions.findVisiblePageIds(
                        master = false,
                        organizationIds = setOf(UUID(0, 0)),
                        adminOrganizationIds = setOf(UUID(0, 0)),
                        organizationId = null,
                        demoActor = false,
                        demoOrganizationId = demoOrganizationId,
                        actorId = UUID.randomUUID(),
                        search = "",
                        archived = false,
                        pageable = PageRequest.of(0, 100),
                    )
                val demoPage =
                    competitions.findVisiblePageIds(
                        master = false,
                        organizationIds = setOf(demoOrganizationId),
                        adminOrganizationIds = setOf(demoOrganizationId),
                        organizationId = demoOrganizationId,
                        demoActor = true,
                        demoOrganizationId = demoOrganizationId,
                        actorId = UUID.fromString("e1000000-0000-4000-8000-000000000017"),
                        search = "",
                        archived = false,
                        pageable = PageRequest.of(0, 100),
                    )

                assertTrue(demoOpenCompetition.id !in ordinaryPage.content)
                assertTrue(demoOpenCompetition.id in demoPage.content)

                val organizationVisible =
                    competitions
                        .findVisibleArchivedForAccess(
                            CompetitionStatus.ARCHIVED,
                            master = false,
                            organizationId = organization.id,
                            demoActor = false,
                            demoOrganizationId = DemoTenantBoundary.demoOrganizationId,
                        ).mapNotNull { it.id }
                        .toSet()
                val publicVisible =
                    competitions
                        .findVisibleArchivedForAccess(
                            CompetitionStatus.ARCHIVED,
                            master = false,
                            organizationId = null,
                            demoActor = false,
                            demoOrganizationId = DemoTenantBoundary.demoOrganizationId,
                        ).mapNotNull { it.id }
                        .toSet()
                val masterVisible =
                    competitions
                        .findVisibleArchivedForAccess(
                            CompetitionStatus.ARCHIVED,
                            master = true,
                            organizationId = null,
                            demoActor = false,
                            demoOrganizationId = DemoTenantBoundary.demoOrganizationId,
                        ).mapNotNull { it.id }
                        .toSet()

                assertTrue(matchingArchive.id in organizationVisible)
                assertTrue(publicArchive.id in organizationVisible)
                assertTrue(lockedArchive.id !in organizationVisible)
                assertTrue(activeCompetition.id !in organizationVisible)
                assertEquals(
                    setOf(publicArchive.id),
                    publicVisible.intersect(setOf(matchingArchive.id, lockedArchive.id, publicArchive.id, activeCompetition.id)),
                )
                assertTrue(matchingArchive.id in masterVisible)
                assertTrue(publicArchive.id in masterVisible)
                assertTrue(lockedArchive.id !in masterVisible)
                assertTrue(activeCompetition.id !in masterVisible)
            }
        }
    }

    @Test
    fun `round trigger rejects a panel from another competition`() {
        withMariaDb { jdbcUrl, password ->
            startApplication(jdbcUrl, password, "test").use { context ->
                val jdbc = context.getBean(JdbcTemplate::class.java)
                val plans = context.getBean(JudgingRoundCommandRepository::class.java)
                val versionId =
                    UUID.fromString(
                        jdbc.queryForObject("SELECT id FROM style_guideline_versions ORDER BY id LIMIT 1", String::class.java)!!,
                    )
                val categoryNumber =
                    jdbc.queryForObject(
                        "SELECT category_number FROM style_categories WHERE version_id = ? ORDER BY category_number LIMIT 1",
                        Int::class.java,
                        versionId.toString(),
                    )!!
                val firstCompetition = UUID.randomUUID()
                val secondCompetition = UUID.randomUUID()
                val firstSite = UUID.randomUUID()
                val secondSite = UUID.randomUUID()
                val foreignPanelId = UUID.randomUUID()
                val roundId = UUID.randomUUID()

                for (competitionId in listOf(firstCompetition, secondCompetition)) {
                    jdbc.update("INSERT INTO competitions (id, name) VALUES (?, ?)", competitionId.toString(), "Trigger ownership test")
                    jdbc.update(
                        "INSERT INTO competition_style_versions (competition_id, version_id) VALUES (?, ?)",
                        competitionId.toString(),
                        versionId.toString(),
                    )
                }
                jdbc.update(
                    "INSERT INTO judging_sites (id, competition_id, version_id, category_number, name) VALUES (?, ?, ?, ?, ?)",
                    firstSite.toString(),
                    firstCompetition.toString(),
                    versionId.toString(),
                    categoryNumber,
                    "First site",
                )
                jdbc.update(
                    "INSERT INTO judging_sites (id, competition_id, version_id, category_number, name) VALUES (?, ?, ?, ?, ?)",
                    secondSite.toString(),
                    secondCompetition.toString(),
                    versionId.toString(),
                    categoryNumber,
                    "Second site",
                )
                jdbc.update(
                    "INSERT INTO judging_panels (id, competition_id, site_id, name) VALUES (?, ?, ?, ?)",
                    foreignPanelId.toString(),
                    secondCompetition.toString(),
                    secondSite.toString(),
                    "Second competition panel",
                )

                plans.insertRound(
                    JudgingRound(roundId, firstSite, JudgingStage.PRELIMINARY, "First round", false, emptyList()),
                )

                assertThrows(TransientDataAccessResourceException::class.java) {
                    plans.assignPanel(roundId, JudgingPanel(foreignPanelId, secondSite, "Second competition panel", emptyList()))
                }
                assertEquals(
                    null,
                    jdbc.queryForObject("SELECT panel_id FROM judging_rounds WHERE id = ?", String::class.java, roundId.toString()),
                )

                val invalidRoundId = UUID.randomUUID()
                assertThrows(TransientDataAccessResourceException::class.java) {
                    jdbc.update(
                        """
                        INSERT INTO judging_rounds (id, site_id, stage, name, panel_managed, panel_id)
                        VALUES (?, ?, 'PRELIMINARY', 'Invalid cross-competition round', TRUE, ?)
                        """.trimIndent(),
                        invalidRoundId.toString(),
                        firstSite.toString(),
                        foreignPanelId.toString(),
                    )
                }
                assertEquals(
                    0,
                    jdbc.queryForObject("SELECT COUNT(*) FROM judging_rounds WHERE id = ?", Int::class.java, invalidRoundId.toString()),
                )
            }
        }
    }

    @Test
    fun verifyBrowserEndToEnd() {
        val backend = Path.of("").toAbsolutePath()
        val frontend = backend.resolveSibling("frontend")
        val openApi = temp.resolve("openapi.json")
        OpenApiExport.main(arrayOf(openApi.toString()))
        runCommand(frontend, "npm", "run", "generate:api", env = mapOf("OPENAPI_FILE" to openApi.toString()))
        runCommand(frontend, "npm", "run", "build")
        withMariaDb { jdbcUrl, password ->
            startApplication(
                jdbcUrl,
                password,
                "test",
                "--spring.liquibase.change-log=classpath:db/changelog/db.changelog-local.json",
            ).use { context ->
                val competitionId = "e3000000-0000-4000-8000-000000000001"
                val currentCompetitionId = "e3000000-0000-4000-8000-000000000002"
                val jdbc = context.getBean(JdbcTemplate::class.java)
                assertEquals(
                    1,
                    jdbc.queryForObject(
                        "SELECT COUNT(*) FROM organizations WHERE id = '00000000-0000-0000-0000-000000000001' AND name = 'Demo-organisasjon' AND organization_number = '000000000'",
                        Int::class.java,
                    ),
                )
                assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM competitions", Int::class.java))
                assertEquals(
                    20,
                    jdbc.queryForObject("SELECT COUNT(*) FROM app_users WHERE email LIKE '%@bryggetest.example'", Int::class.java),
                )
                val masterEmail = "e2e-master-${UUID.randomUUID()}@bryggetest.example"
                val masterPassword = UUID.randomUUID().toString()
                val masterUserId = UUID.randomUUID().toString()
                jdbc.update(
                    "INSERT INTO app_users (id, display_name, email) VALUES (?, ?, ?)",
                    masterUserId,
                    "E2E Master",
                    masterEmail,
                )
                val masterPasswordHash = context.getBean(PasswordEncoder::class.java).encode(masterPassword)
                jdbc.update("INSERT INTO local_accounts (password_hash, user_id) VALUES (?, ?)", masterPasswordHash, masterUserId)
                jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'MASTER'), (?, 'BREWER')", masterUserId, masterUserId)
                jdbc.update(
                    "INSERT INTO organization_memberships (id, organization_id, user_id, role) VALUES (?, ?, ?, 'JUDGE')",
                    UUID.randomUUID().toString(),
                    "00000000-0000-0000-0000-000000000001",
                    masterUserId,
                )
                val env = mapOf("MYSQL_PWD" to password, "E2E_MASTER_EMAIL" to masterEmail, "E2E_MASTER_PASSWORD" to masterPassword)
                verifyCategorySelections(
                    jdbc,
                    context.getBean(CompetitionCreationService::class.java),
                    context.getBean(CompetitionUpdateService::class.java),
                    competitionId,
                )
                val rounds =
                    jdbc
                        .queryForList(
                            """
                            SELECT r.id, r.name FROM judging_rounds r JOIN judging_sites s ON s.id = r.site_id
                            WHERE s.competition_id = ?
                            """.trimIndent(),
                            competitionId,
                        ).associate { it.getValue("id").toString() to it.getValue("name").toString() }
                assertEquals(10, rounds.size)
                val mapper = context.getBean(ObjectMapper::class.java)
                mapper.writeValue(temp.resolve("rounds.json").toFile(), rounds)
                val backendPort = checkNotNull((context as WebServerApplicationContext).webServer).port
                runCommand(
                    frontend,
                    "node",
                    "tests/bryggetest-e2e.ts",
                    "$backendPort",
                    "$temp",
                    database,
                    competitionId,
                    currentCompetitionId,
                    env = env,
                )

                val downloads = mapper.readTree(temp.resolve("downloads.json").toFile()).toList()
                assertEquals(43, downloads.size)
                for (download in downloads) {
                    val name = rounds.getValue(download.required("roundId").asString())
                    val pdfFile = temp.resolve(download.required("file").asString()).toFile()
                    Loader.loadPDF(pdfFile).use { pdf ->
                        val text = PDFTextStripper().getText(pdf).replace(Regex("\\s+"), " ")
                        assertTrue(text.contains(name), "${pdfFile.name} should contain $name")
                        for (other in rounds.values.filterNot { it == name }) {
                            assertTrue(!text.contains(other), "${pdfFile.name} should exclude $other")
                        }
                        assertEquals(3, Regex("Anonymisert nr\\.").findAll(text).count(), pdfFile.name)
                    }
                }
            }
        }
    }

    @Test
    fun verifyBundledStyleDefinitionsThroughApi() {
        withMariaDb { jdbcUrl, password ->
            startApplication(
                jdbcUrl,
                password,
                "local",
                "--spring.liquibase.drop-first=true",
                "--spring.liquibase.change-log=classpath:db/changelog/db.changelog-local.json",
            ).use { context ->
                val mapper = context.getBean(ObjectMapper::class.java)
                val mvc =
                    MockMvcBuilders
                        .webAppContextSetup(context as WebApplicationContext)
                        .addFilter<DefaultMockMvcBuilder>(context.getBean("springSecurityFilterChain", Filter::class.java), "/*")
                        .build()
                val auth = "/api/v1/auth"
                val authEmail = "arrangor01@bryggetest.example"
                val authPassword = UUID.randomUUID().toString()
                val jdbc = context.getBean(JdbcTemplate::class.java)
                val authUserId =
                    jdbc.queryForObject(
                        "SELECT id FROM app_users WHERE email = ?",
                        String::class.java,
                        authEmail,
                    )!!
                val encodedPassword = context.getBean(PasswordEncoder::class.java).encode(authPassword)
                jdbc.update("UPDATE local_accounts SET password_hash = ? WHERE user_id = ?", encodedPassword, authUserId)
                val session = MockHttpSession()
                val csrf =
                    mapper
                        .readTree(
                            mvc
                                .perform(get("$auth/csrf").session(session))
                                .andReturn()
                                .response.contentAsByteArray,
                        ).required("token")
                        .asString()
                val login =
                    mvc
                        .perform(
                            post("$auth/login")
                                .session(session)
                                .header("X-CSRF-TOKEN", csrf)
                                .param("email", authEmail)
                                .param("password", authPassword),
                        ).andReturn()
                assertEquals(204, login.response.status)
                val authenticated = login.request.session as MockHttpSession
                val index = mvc.perform(get("/api/v1/style-guidelines").session(authenticated)).andReturn().response
                assertEquals(200, index.status)
                val listed = mapper.readTree(index.contentAsByteArray).toList().associateBy { it.required("name").asString() }
                val expected =
                    mapOf(
                        "Norbrygg" to mapOf("2025-12-01" to 69),
                        "Brewers Association" to mapOf("2026" to 169),
                        "BJCP" to mapOf("2021" to 128, "2015" to 123),
                        "BJCP – Mjød" to mapOf("2015" to 13),
                        "BJCP – Sider" to mapOf("2025" to 16, "2015" to 11),
                        "SHBF" to mapOf("2020" to 86),
                        "Danske Øldommere" to mapOf("2022" to 68),
                        "World Beer Awards" to mapOf("2026" to 109),
                        "Brussels Beer Challenge" to mapOf("2026" to 97),
                        "European Beer Star" to mapOf("2026" to 77),
                    )
                assertTrue(listed.keys.containsAll(expected.keys), "All bundled style guides should appear in the API")
                var displayedStyles = 0
                for ([name, expectedVersions] in expected) {
                    val guideId = listed.getValue(name).required("id").asString()
                    val guideResponse =
                        mvc.perform(get("/api/v1/style-guidelines/$guideId").session(authenticated)).andReturn().response
                    assertEquals(200, guideResponse.status, name)
                    val versions =
                        mapper
                            .readTree(guideResponse.contentAsByteArray)
                            .required("versions")
                            .toList()
                            .associateBy { it.required("label").asString() }
                    assertTrue(versions.keys.containsAll(expectedVersions.keys), "$name should list each bundled version")
                    for ([label, count] in expectedVersions) {
                        val versionId = versions.getValue(label).required("id").asString()
                        val versionResponse =
                            mvc
                                .perform(get("/api/v1/style-guidelines/$guideId/versions/$versionId").session(authenticated))
                                .andReturn()
                                .response
                        assertEquals(200, versionResponse.status, "$name $label")
                        val categories = mapper.readTree(versionResponse.contentAsByteArray).required("categories").toList()
                        val styles = categories.flatMap { it.required("styles").toList() }
                        assertTrue(categories.isNotEmpty(), "$name $label should show categories")
                        assertEquals(count, styles.size, "$name $label should show all styles")
                        assertTrue(styles.all { it.required("name").asString().isNotBlank() }, "$name $label style names should be visible")
                        displayedStyles += styles.size
                    }
                }
                assertEquals(expected.values.sumOf { it.values.sum() }, displayedStyles)
            }
        }
    }

    @Test
    fun `local startup publishes Bryggetest and reports startup status`() {
        withMariaDb { jdbcUrl, password ->
            val logger = LoggerFactory.getLogger(LocalStartupStatus::class.java) as Logger
            val logs = ListAppender<ILoggingEvent>()
            val application =
                SpringApplication(BryggerkonkurranseApplication::class.java).apply {
                    addInitializers(
                        ApplicationContextInitializer<ConfigurableApplicationContext> {
                            logs.start()
                            logger.addAppender(logs)
                        },
                    )
                }
            try {
                startApplication(
                    jdbcUrl,
                    password,
                    "local",
                    "--spring.liquibase.drop-first=true",
                    "--spring.liquibase.change-log=classpath:db/changelog/db.changelog-local.json",
                    application = application,
                ).use { context ->
                    val jdbc = context.getBean(JdbcTemplate::class.java)
                    assertEquals(
                        1,
                        jdbc.queryForObject(
                            "SELECT COUNT(*) FROM organizations WHERE id = '00000000-0000-0000-0000-000000000001' AND name = 'Demo-organisasjon' AND organization_number = '000000000'",
                            Int::class.java,
                        ),
                    )
                    assertEquals(
                        0,
                        jdbc.queryForObject("SELECT COUNT(*) FROM competitions WHERE organization_id IS NULL", Int::class.java),
                    )
                    assertEquals(
                        2,
                        jdbc.queryForObject(
                            "SELECT COUNT(*) FROM competitions WHERE organization_id = '00000000-0000-0000-0000-000000000001'",
                            Int::class.java,
                        ),
                    )
                    assertEquals(
                        0,
                        jdbc.queryForObject("SELECT COUNT(*) FROM app_users WHERE email = 'axelwulff@mac.com'", Int::class.java),
                    )
                    assertEquals(
                        1,
                        jdbc.queryForObject(
                            """
                            SELECT COUNT(*) FROM competition_result_publications p
                            JOIN competitions c ON c.id = p.competition_id
                            WHERE c.name LIKE 'Bryggetest %' AND p.published_at IS NOT NULL
                            """.trimIndent(),
                            Int::class.java,
                        ),
                    )
                    assertEquals(
                        0,
                        jdbc.queryForObject(
                            """
                            SELECT COUNT(*) FROM app_users u
                            JOIN local_accounts a ON a.user_id = u.id
                            JOIN user_roles r ON r.user_id = u.id
                            WHERE u.email = 'axelwulff@mac.com' AND r.role = 'BREWER'
                            """.trimIndent(),
                            Int::class.java,
                        ),
                    )
                    assertEquals(
                        0,
                        jdbc.queryForObject(
                            "SELECT COUNT(*) FROM app_users u JOIN user_roles r ON r.user_id = u.id WHERE u.email = 'axelwulff@mac.com' AND r.role = 'MASTER'",
                            Int::class.java,
                        ),
                    )
                    assertTrue(logs.list.any { it.formattedMessage.startsWith("Lokal oppstart fullført.") })
                    assertEquals(
                        8,
                        jdbc.queryForObject(
                            "SELECT COUNT(*) FROM style_version_sources WHERE original_file = TRUE",
                            Int::class.java,
                        ),
                    )
                }
            } finally {
                logger.detachAppender(logs)
                logs.stop()
            }
        }
    }

    @Test
    fun `Playwright completes three competition lifecycles from first organization registration`() {
        val frontend = Path.of("").toAbsolutePath().resolveSibling("frontend")
        runCommand(frontend, "npx", "playwright", "--version")
        withMariaDb { jdbcUrl, password ->
            startApplication(jdbcUrl, password, "test").use { context ->
                val port = checkNotNull((context as WebServerApplicationContext).webServer).port
                runCommand(
                    frontend,
                    "npx",
                    "playwright",
                    "test",
                    "tests/competition-lifecycle.spec.ts",
                    env = mapOf("E2E_BASE_URL" to "http://127.0.0.1:$port"),
                )
            }
        }
    }

    private val database = "brygge_e2e"

    private fun startApplication(
        jdbcUrl: String,
        password: String,
        profile: String,
        vararg extraArgs: String,
        application: SpringApplication = SpringApplication(BryggerkonkurranseApplication::class.java),
    ) = application.run(
        "--spring.config.location=classpath:/application.yaml",
        "--spring.profiles.active=$profile",
        *extraArgs,
        "--spring.datasource.url=$jdbcUrl",
        "--spring.datasource.username=root",
        "--spring.datasource.password=$password",
        "--server.address=127.0.0.1",
        "--server.port=0",
        "--management.server.port=0",
        "--spring.mail.host=localhost",
        "--app.public-url=http://localhost",
        "--app.password-reset.from=noreply@example.test",
    )

    private fun withMariaDb(action: (jdbcUrl: String, password: String) -> Unit) {
        val backend = Path.of("").toAbsolutePath()
        val socket = temp.resolve("db.sock")
        val data = temp.resolve("data")
        val init = temp.resolve("init.sql")
        val password = UUID.randomUUID().toString()
        val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val jdbcUrl = "jdbc:mariadb://127.0.0.1:$port/$database?sslMode=disable"
        Files.writeString(
            init,
            """
            ALTER USER 'root'@'localhost' IDENTIFIED BY '$password';
            CREATE DATABASE $database CHARACTER SET utf8mb4 COLLATE utf8mb4_uca1400_ai_ci;
            """.trimIndent(),
        )

        runCommand(backend, "mariadb-install-db", "--no-defaults", "--datadir=$data", "--auth-root-authentication-method=normal")
        val databaseLog = temp.resolve("mariadb.log")
        val maria =
            ProcessBuilder(
                "mariadbd",
                "--no-defaults",
                "--datadir=$data",
                "--socket=$socket",
                "--pid-file=${temp.resolve("db.pid")}",
                "--bind-address=127.0.0.1",
                "--port=$port",
                "--init-file=$init",
            ).redirectErrorStream(true).redirectOutput(databaseLog.toFile()).start()
        try {
            var ready = false
            for (attempt in 1..100) {
                check(maria.isAlive) { databaseLog.readText() }
                ready =
                    runCatching { DriverManager.getConnection(jdbcUrl, "root", password).use { it.isValid(1) } }
                        .getOrDefault(false)
                if (ready) break
                Thread.sleep(100)
            }
            check(ready) { databaseLog.readText() }
            action(jdbcUrl, password)
        } finally {
            maria.destroy()
            if (!maria.waitFor(10, TimeUnit.SECONDS)) {
                maria.destroyForcibly()
                maria.waitFor(10, TimeUnit.SECONDS)
            }
        }
    }

    private fun verifyCategorySelections(
        jdbc: JdbcTemplate,
        creator: CompetitionCreationService,
        updater: CompetitionUpdateService,
        fixtureId: String,
    ) {
        val version =
            jdbc.queryForObject(
                "SELECT version_id FROM competition_style_versions WHERE competition_id = ?",
                String::class.java,
                fixtureId,
            )!!
        val owner = UUID.randomUUID()
        val organizationId = UUID.randomUUID()
        jdbc.update("INSERT INTO app_users (id, display_name) VALUES (?, 'Category test organizer')", owner.toString())
        jdbc.update(
            "INSERT INTO organizations (id, name, organization_number) VALUES (?, 'Category test organization', ?)",
            organizationId.toString(),
            uniqueOrganizationNumber(),
        )
        jdbc.update(
            "INSERT INTO organization_memberships (id, organization_id, user_id, role) VALUES (?, ?, ?, 'ORGANIZER')",
            UUID.randomUUID().toString(),
            organizationId.toString(),
            owner.toString(),
        )
        val restricted =
            CompetitionWrite(
                "Category selection check",
                styleVersionIds = listOf(UUID.fromString(version)),
                styleCategorySelections = listOf(CompetitionCategorySelection(UUID.fromString(version), listOf(1))),
            )
        (val id, val styleVersions) = creator.create(owner, restricted)
        try {
            assertEquals(listOf(1), styleVersions.single().categoryNumbers)
            assertTrue(
                updater
                    .update(
                        id,
                        owner,
                        restricted.copy(
                            styleVersionIds = emptyList(),
                            styleCategorySelections = emptyList(),
                        ),
                    ).styleVersions
                    .isEmpty(),
            )
            assertThrows(DataIntegrityViolationException::class.java) {
                jdbc.update(
                    "INSERT INTO competition_style_categories (competition_id, version_id, category_number) VALUES (?, ?, 1)",
                    id.toString(),
                    version,
                )
            }
            assertEquals(
                listOf(1),
                updater
                    .update(id, owner, restricted)
                    .styleVersions
                    .single()
                    .categoryNumbers,
            )
        } finally {
            jdbc.update("DELETE FROM competitions WHERE id = ?", id.toString())
            jdbc.update("DELETE FROM organization_memberships WHERE user_id = ?", owner.toString())
            jdbc.update("DELETE FROM app_users WHERE id = ?", owner.toString())
        }
    }

    private fun uniqueOrganizationNumber(): String = (100_000_000L + Math.floorMod(System.nanoTime(), 900_000_000L)).toString()

    private fun runCommand(
        directory: Path,
        vararg command: String,
        env: Map<String, String> = emptyMap(),
    ) {
        val log = Files.createTempFile(temp, "command-", ".log")
        val process =
            ProcessBuilder(*command)
                .directory(directory.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .apply { environment().putAll(env) }
                .start()
        if (!process.waitFor(120, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            error("Timed out running ${command.first()}\n${log.readText()}")
        }
        check(process.exitValue() == 0) { "${command.first()} failed\n${log.readText()}" }
        print(log.readText())
    }
}
