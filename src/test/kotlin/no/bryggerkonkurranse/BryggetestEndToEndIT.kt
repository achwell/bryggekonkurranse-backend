package no.bryggerkonkurranse

import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.boot.SpringApplication
import org.springframework.boot.web.server.context.WebServerApplicationContext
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
    fun `Brygger 01 sees the same published rankings with and without review sharing`() {
        val backend = Path.of("").toAbsolutePath()
        val frontend = backend.resolveSibling("frontend")
        val openApi = temp.resolve("openapi.json")
        OpenApiExport.main(arrayOf(openApi.toString()))
        runCommand(frontend, "npm", "run", "generate:api", env = mapOf("OPENAPI_FILE" to openApi.toString()))
        runCommand(frontend, "npm", "run", "build")
        val socket = temp.resolve("db.sock")
        val data = temp.resolve("data")
        val init = temp.resolve("init.sql")
        val password = UUID.randomUUID().toString()
        val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        val database = "brygge_e2e"
        val jdbcUrl = "jdbc:mariadb://127.0.0.1:$port/$database?sslMode=disable"
        Files.writeString(
            init, """
            ALTER USER 'root'@'localhost' IDENTIFIED BY '$password';
            CREATE DATABASE $database CHARACTER SET utf8mb4 COLLATE utf8mb4_uca1400_ai_ci;
        """.trimIndent()
        )

        runCommand(backend, "mariadb-install-db", "--no-defaults", "--datadir=$data", "--auth-root-authentication-method=normal")
        val databaseLog = temp.resolve("mariadb.log")
        val maria = ProcessBuilder(
            "mariadbd", "--no-defaults", "--datadir=$data", "--socket=$socket", "--pid-file=${temp.resolve("db.pid")}",
            "--bind-address=127.0.0.1", "--port=$port", "--init-file=$init",
        ).redirectErrorStream(true).redirectOutput(databaseLog.toFile()).start()
        try {
            var ready = false
            for (attempt in 1..100) {
                check(maria.isAlive) { databaseLog.readText() }
                ready = runCatching { DriverManager.getConnection(jdbcUrl, "root", password).use { it.isValid(1) } }
                    .getOrDefault(false)
                if (ready) break
                Thread.sleep(100)
            }
            check(ready) { databaseLog.readText() }
            SpringApplication.run(
                BryggerkonkurranseApplication::class.java,
                "--spring.config.location=classpath:/application.yaml",
                "--spring.profiles.active=test",
                "--spring.datasource.url=$jdbcUrl",
                "--spring.datasource.username=root",
                "--spring.datasource.password=$password",
                "--server.address=127.0.0.1",
                "--server.port=0",
                "--spring.mail.host=localhost",
                "--app.public-url=http://localhost",
                "--app.password-reset.from=noreply@example.test",
            ).use { context ->
                val competitionId = "e3000000-0000-4000-8000-000000000001"
                val jdbc = context.getBean(JdbcTemplate::class.java)
                assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM competitions", Int::class.java))
                val env = mapOf("MYSQL_PWD" to password)
                runCommand(backend, "bash", "scripts/setup-testdata.sh", "--socket=$socket", "--user=root", database, env = env)
                val rounds = jdbc.queryForList(
                    """
                    SELECT r.id, r.name FROM judging_rounds r JOIN judging_sites s ON s.id = r.site_id
                    WHERE s.competition_id = ?
                """.trimIndent(), competitionId
                ).associate { it.getValue("id").toString() to it.getValue("name").toString() }
                assertEquals(10, rounds.size)
                val mapper = context.getBean(ObjectMapper::class.java)
                mapper.writeValue(temp.resolve("rounds.json").toFile(), rounds)
                val backendPort = checkNotNull((context as WebServerApplicationContext).webServer).port
                runCommand(frontend, "node", "tests/bryggetest-e2e.mjs", "$backendPort", "$temp", database, competitionId, env = env)

                val downloads = mapper.readTree(temp.resolve("downloads.json").toFile()).toList()
                assertEquals(42, downloads.size)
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
        } finally {
            maria.destroy()
            if (!maria.waitFor(10, TimeUnit.SECONDS)) {
                maria.destroyForcibly()
                maria.waitFor(10, TimeUnit.SECONDS)
            }
        }
    }

    private fun runCommand(directory: Path, vararg command: String, env: Map<String, String> = emptyMap()) {
        val log = Files.createTempFile(temp, "command-", ".log")
        val process = ProcessBuilder(*command).directory(directory.toFile())
            .redirectErrorStream(true).redirectOutput(log.toFile())
            .apply { environment().putAll(env) }.start()
        if (!process.waitFor(120, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            error("Timed out running ${command.first()}\n${log.readText()}")
        }
        check(process.exitValue() == 0) { "${command.first()} failed\n${log.readText()}" }
        print(log.readText())
    }
}
