package no.bryggerkonkurranse

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import no.bryggerkonkurranse.configuration.LocalStartupStatus
import no.bryggerkonkurranse.model.CompetitionCategorySelection
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingPanel
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.service.CompetitionService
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
import org.springframework.jdbc.core.JdbcTemplate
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
    fun `round trigger rejects a panel from another competition`() {
        withMariaDb { jdbcUrl, password ->
            startApplication(jdbcUrl, password, "test").use { context ->
                val jdbc = context.getBean(JdbcTemplate::class.java)
                val plans = context.getBean(JudgingPlanRepository::class.java)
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
    fun `Brygger 01 sees the same published rankings with and without review sharing`() {
        val backend = Path.of("").toAbsolutePath()
        val frontend = backend.resolveSibling("frontend")
        val openApi = temp.resolve("openapi.json")
        OpenApiExport.main(arrayOf(openApi.toString()))
        runCommand(frontend, "npm", "run", "generate:api", env = mapOf("OPENAPI_FILE" to openApi.toString()))
        runCommand(frontend, "npm", "run", "build")
        val socket = temp.resolve("db.sock")
        withMariaDb { jdbcUrl, password ->
            startApplication(jdbcUrl, password, "test").use { context ->
                val competitionId = "e3000000-0000-4000-8000-000000000001"
                val currentCompetitionId = "e3000000-0000-4000-8000-000000000002"
                val jdbc = context.getBean(JdbcTemplate::class.java)
                assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM competitions", Int::class.java))
                val env = mapOf("MYSQL_PWD" to password)
                runCommand(backend, "bash", "scripts/setup-testdata.sh", "--socket=$socket", "--user=root", database, env = env)
                val categoryCompetition = verifyCategorySelections(jdbc, context.getBean(CompetitionService::class.java), competitionId)
                runCommand(
                    backend,
                    "bash",
                    "scripts/setup-testdata.sh",
                    "--reset",
                    "--socket=$socket",
                    "--user=root",
                    database,
                    env = env,
                )
                assertEquals(
                    1,
                    jdbc.queryForObject(
                        "SELECT COUNT(*) FROM competition_style_categories WHERE competition_id = ?",
                        Int::class.java,
                        categoryCompetition.toString(),
                    ),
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
                    "tests/bryggetest-e2e.mjs",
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
    fun `local startup publishes Bryggetest and confirms it in the log`() {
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
                    application = application,
                ).use { context ->
                    val jdbc = context.getBean(JdbcTemplate::class.java)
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
                        1,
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
                    assertTrue(
                        logs.list.any {
                            it.formattedMessage == "Lokal oppstart fullført. Databasen er nullstilt og Bryggetest er publisert."
                        },
                    )
                    assertEquals(
                        7,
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
        competitions: CompetitionService,
        fixtureId: String,
    ): UUID {
        val version =
            jdbc.queryForObject(
                "SELECT version_id FROM competition_style_versions WHERE competition_id = ?",
                String::class.java,
                fixtureId,
            )!!
        val owner = UUID.randomUUID()
        jdbc.update("INSERT INTO app_users (id, display_name) VALUES (?, 'Category test organizer')", owner.toString())
        jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'ORGANIZER')", owner.toString())
        val restricted =
            CompetitionWrite(
                "Category selection check",
                styleVersionIds = listOf(UUID.fromString(version)),
                styleCategorySelections = listOf(CompetitionCategorySelection(UUID.fromString(version), listOf(1))),
            )
        val competition = competitions.create(owner, restricted)
        assertEquals(listOf(1), competition.styleVersions.single().categoryNumbers)
        assertTrue(
            competitions
                .update(
                    competition.id,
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
                competition.id.toString(),
                version,
            )
        }
        assertEquals(
            listOf(1),
            competitions
                .update(competition.id, owner, restricted)
                .styleVersions
                .single()
                .categoryNumbers,
        )
        return competition.id
    }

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
