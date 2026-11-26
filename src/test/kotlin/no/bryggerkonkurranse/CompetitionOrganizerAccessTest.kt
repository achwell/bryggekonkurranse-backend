package no.bryggerkonkurranse

import jakarta.servlet.Filter
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import no.bryggerkonkurranse.model.JudgeCriterion
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.JudgeSheet
import no.bryggerkonkurranse.model.SampleBody
import no.bryggerkonkurranse.model.SampleCarbonation
import no.bryggerkonkurranse.model.SampleClarity
import no.bryggerkonkurranse.model.SampleColor
import no.bryggerkonkurranse.model.SampleContainer
import no.bryggerkonkurranse.model.SampleFill
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.math.BigDecimal
import java.time.LocalDate
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionResultRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPlanRepository
import no.bryggerkonkurranse.repository.UserRepository
import no.bryggerkonkurranse.service.CompetitionService
import no.bryggerkonkurranse.service.JudgingPlanService
import org.springframework.boot.SpringApplication
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.context.WebApplicationContext
import org.springframework.web.server.ResponseStatusException
import tools.jackson.databind.ObjectMapper

class CompetitionOrganizerAccessTest {
    @Test
    fun `only owner and admin manage organizers while assigned organizers manage judging`() {
        SpringApplication.run(
            BryggerkonkurranseApplication::class.java,
            "--spring.config.location=classpath:/application.yaml",
            "--spring.datasource.url=jdbc:h2:mem:organizer-access;MODE=MariaDB",
            "--spring.datasource.driver-class-name=org.h2.Driver",
            "--spring.datasource.username=sa",
            "--spring.jpa.hibernate.ddl-auto=create-drop",
            "--spring.liquibase.enabled=false",
            "--server.port=-1",
        ).use { context ->
            val mvc = MockMvcBuilders.webAppContextSetup(context as WebApplicationContext)
                .addFilter<DefaultMockMvcBuilder>(context.getBean("springSecurityFilterChain", Filter::class.java), "/*")
                .build()
            val jdbc = context.getBean(JdbcTemplate::class.java)
            val mapper = context.getBean(ObjectMapper::class.java)
            jdbc.execute("CREATE TABLE registration_state (id CHAR(36) PRIMARY KEY, first_user_created BOOLEAN NOT NULL)")
            jdbc.update("INSERT INTO registration_state VALUES ('00000000-0000-0000-0000-000000000001', FALSE)")
            jdbc.execute("CREATE TABLE style_guideline_settings (id CHAR(36) PRIMARY KEY, default_guideline_id CHAR(36))")
            jdbc.execute("CREATE TABLE profile_pictures (user_id CHAR(36) PRIMARY KEY, revision CHAR(36), content BLOB)")
            jdbc.execute("CREATE TABLE judging_sites (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), version_id CHAR(36), category_number INT, name VARCHAR(160))")
            jdbc.execute("CREATE TABLE judging_site_judges (site_id CHAR(36), judge_id CHAR(36))")
            jdbc.execute("CREATE TABLE judging_rounds (id CHAR(36) PRIMARY KEY, site_id CHAR(36), stage VARCHAR(20), name VARCHAR(160), closed BOOLEAN DEFAULT FALSE)")
            jdbc.execute("CREATE TABLE judging_round_entries (round_id CHAR(36), entry_id CHAR(36))")
            val auth = "/api/v1/auth"
            fun csrf(session: MockHttpSession): String = mapper.readTree(
                mvc.perform(get("$auth/csrf").session(session)).andReturn().response.contentAsByteArray,
            ).required("token").asString()
            fun register(email: String): MockHttpSession {
                val guest = MockHttpSession()
                val body = """{"password":"test-password","profile":{"first_name":"Test","last_name":"User","address":"Gate 1","zip":"0001","city":"Oslo","phone":"12345678","email":"$email"}}"""
                assertEquals(201, mvc.perform(post("$auth/register").session(guest).header("X-CSRF-TOKEN", csrf(guest))
                    .contentType("application/json").content(body)).andReturn().response.status)
                val session = MockHttpSession()
                val login = mvc.perform(post("$auth/login").session(session).header("X-CSRF-TOKEN", csrf(session))
                    .param("email", email).param("password", "test-password")).andReturn()
                assertEquals(204, login.response.status)
                return login.request.session as MockHttpSession
            }
            val admin = register("admin@example.test")
            val owner = register("owner@example.test")
            val assigned = register("assigned@example.test")
            val other = register("other@example.test")
            val brewer = register("brewer@example.test")
            fun id(email: String): String = jdbc.queryForObject("SELECT id FROM app_users WHERE email = ?", String::class.java, email)!!
            val ownerId = id("owner@example.test")
            val assignedId = id("assigned@example.test")
            val otherId = id("other@example.test")
            val brewerId = id("brewer@example.test")
            listOf(ownerId, assignedId, otherId).forEach {
                jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'ORGANIZER')", it)
            }
            listOf(ownerId, assignedId).forEach {
                jdbc.update("DELETE FROM user_roles WHERE user_id = ? AND role = 'BREWER'", it)
            }
            jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'JUDGE')", otherId)
            val competitionId = UUID.randomUUID().toString()
            val otherCompetitionId = UUID.randomUUID().toString()
            val versionId = UUID.randomUUID().toString()
            val entryId = UUID.randomUUID().toString()
            val siteId = UUID.randomUUID().toString()
            val roundId = UUID.randomUUID().toString()
            jdbc.update("INSERT INTO competitions (id, organizer_id, name, judging_stages, preliminary_advances, category_final_advances, judging_started) VALUES (?, ?, ?, ?, 1, 1, FALSE)", competitionId, ownerId, "Competition", "PRELIMINARY,CATEGORY_FINAL,OVERALL_FINAL")
            jdbc.update("INSERT INTO competitions (id, organizer_id, name, judging_stages, preliminary_advances, category_final_advances, judging_started) VALUES (?, ?, ?, ?, 1, 1, FALSE)", otherCompetitionId, otherId, "Other competition", "PRELIMINARY,CATEGORY_FINAL,OVERALL_FINAL")
            jdbc.update("""INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, guideline_name, version_label, category_number, category_name, style_code, style_name, beverage_type)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                entryId, competitionId, brewerId, "Entry", UUID.randomUUID().toString(), versionId, "Guideline", "2025", 1, "Category", "1A", "Style", "BEER")
            jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)", siteId, competitionId, versionId, 1, "Site")
            jdbc.update("INSERT INTO judging_site_judges VALUES (?, ?)", siteId, otherId)
            jdbc.update("INSERT INTO judging_rounds (id, site_id, stage, name) VALUES (?, ?, ?, ?)", roundId, siteId, "PRELIMINARY", "Round")
            jdbc.update("INSERT INTO judging_round_entries VALUES (?, ?)", roundId, entryId)
            val base = "/api/v1/competitions/$competitionId"
            fun getStatus(session: MockHttpSession, path: String) = mvc.perform(get("$base$path").session(session)).andReturn().response.status
            fun write(session: MockHttpSession, path: String, body: String) =
                mvc.perform(put("$base$path").session(session).header("X-CSRF-TOKEN", csrf(session))
                    .contentType("application/json").content(body)).andReturn().response.status
            fun visibleIds(session: MockHttpSession): Set<String> {
                val response = mvc.perform(get("/api/v1/competitions").session(session)).andReturn().response
                assertEquals(200, response.status)
                assertEquals("no-store", response.getHeader("Cache-Control"))
                return mapper.readTree(response.contentAsByteArray).toList().map { it.required("id").asString() }.toSet()
            }
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(owner))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(assigned))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(admin))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(other))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(brewer))
            jdbc.update("DELETE FROM user_roles WHERE user_id = ? AND role = 'BREWER'", otherId)
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(other))
            jdbc.update("DELETE FROM user_roles WHERE user_id = ? AND role = 'JUDGE'", otherId)
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(other))
            assertEquals(200, getStatus(other, ""))
            assertEquals(200, getStatus(other, "/results"))
            jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'BREWER')", otherId)
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(other))
            jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'JUDGE')", otherId)
            assertEquals(200, getStatus(assigned, ""))
            assertEquals(200, getStatus(assigned, "/results"))
            assertEquals(200, getStatus(brewer, ""))
            assertEquals(200, getStatus(other, ""))
            assertEquals(200, getStatus(owner, "/results"))
            assertEquals(200, mvc.perform(get("/api/v1/competitions/$otherCompetitionId").session(owner)).andReturn().response.status)
            assertEquals(200, getStatus(owner, "/judging"))
            assertEquals(200, getStatus(admin, "/judging"))
            assertEquals(403, getStatus(assigned, "/judging"))
            assertEquals(403, getStatus(assigned, "/results/preview"))
            assertEquals(403, getStatus(assigned, "/organizers"))
            assertEquals(403, write(assigned, "", """{"name":"Changed"}"""))
            assertEquals(403, mvc.perform(delete(base).session(assigned).header("X-CSRF-TOKEN", csrf(assigned))).andReturn().response.status)
            assertEquals(403, mvc.perform(post("$base/results/publish").session(assigned).header("X-CSRF-TOKEN", csrf(assigned))).andReturn().response.status)
            assertEquals(403, write(assigned, "/judging/sites/$siteId", """{"name":"Denied","judgeIds":[]}"""))
            assertEquals(403, getStatus(other, "/judging"))
            assertEquals(403, getStatus(brewer, "/judging"))
            assertEquals(400, write(owner, "/organizers", """{"organizerIds":["$brewerId"]}"""))
            assertEquals(400, write(owner, "/organizers", """{"organizerIds":["$ownerId"]}"""))
            assertEquals(400, write(owner, "/organizers", """{"organizerIds":["${UUID.randomUUID()}"]}"""))
            assertEquals(400, write(owner, "/organizers", """{"organizerIds":["$assignedId","$assignedId"]}"""))
            assertEquals(204, write(owner, "/organizers", """{"organizerIds":["$assignedId"]}"""))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(assigned))
            val details = mvc.perform(get(base).session(assigned)).andReturn().response
            assertEquals(assignedId, mapper.readTree(details.contentAsByteArray).required("coOrganizerIds").get(0).asString())
            val workspace = mvc.perform(get("$base/judging").session(assigned)).andReturn().response
            assertEquals(200, workspace.status)
            val data = mapper.readTree(workspace.contentAsByteArray)
            assertEquals(entryId, data.required("entries").get(0).required("id").asString())
            assertEquals(roundId, data.required("rounds").get(0).required("id").asString())
            assertEquals(otherId, data.required("judges").get(0).required("id").asString())
            fun invalidSite(language: String) = mvc.perform(
                put("$base/judging/sites/$siteId").session(assigned).header("X-CSRF-TOKEN", csrf(assigned))
                    .header("Accept-Language", language).contentType("application/json")
                    .content("""{"name":"Changed","judgeIds":["${UUID.randomUUID()}"]}"""),
            ).andReturn().response
            assertEquals("Select users with the JUDGE role.", invalidSite("en-GB").errorMessage)
            assertEquals("Velg brukere med rollen JUDGE.", invalidSite("nb-NO").errorMessage)
            assertEquals(200, write(assigned, "/judging/sites/$siteId", """{"name":"Changed","judgeIds":["$otherId"]}"""))
            assertEquals(403, write(other, "/judging/sites/$siteId", """{"name":"Denied","judgeIds":[]}"""))
            assertEquals(403, getStatus(assigned, "/organizers"))
            assertEquals(403, write(assigned, "/organizers", """{"organizerIds":["$otherId"]}"""))
            assertEquals(204, write(admin, "/organizers", """{"organizerIds":["$assignedId","$otherId"]}"""))
            assertEquals(200, getStatus(other, "/judging"))
            jdbc.update("DELETE FROM user_roles WHERE user_id = ? AND role = 'ORGANIZER'", assignedId)
            assertEquals(403, getStatus(assigned, "/judging"))
            val inactive = mvc.perform(get("$base/organizers").session(owner)).andReturn().response
            val candidates = mapper.readTree(inactive.contentAsByteArray).required("candidates").toList()
            assertEquals(false, candidates.single { it.required("id").asString() == assignedId }.required("active").asBoolean())
            jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'ORGANIZER')", assignedId)
            assertEquals(200, getStatus(assigned, "/judging"))
            assertEquals(204, write(owner, "/organizers", """{"organizerIds":["$otherId"]}"""))
            assertEquals(403, getStatus(assigned, "/judging"))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(assigned))
            assertEquals(200, getStatus(assigned, ""))
            assertEquals(200, getStatus(assigned, "/results"))
            assertEquals(204, write(admin, "/organizers", """{"organizerIds":[]}"""))
            assertEquals(403, getStatus(other, "/judging"))
            assertEquals(400, write(owner, "", """{"name":"Competition","judgingStages":[]}"""))
            assertEquals(400, write(owner, "", """{"name":"Competition","judgingStages":["OVERALL_FINAL","PRELIMINARY"]}"""))
            assertEquals(400, write(owner, "", """{"name":"Competition","preliminaryAdvances":0}"""))
            assertEquals(409, write(owner, "", """{"name":"Competition","judgingStages":["PRELIMINARY"]}"""))

            val plan = object : JudgingPlanRepository(jdbc) {
                override fun syncSites(competitionId: UUID) = Unit
            }
            val service = JudgingPlanService(
                context.getBean(CompetitionService::class.java), plan,
                context.getBean(BeerEntryRepository::class.java), context.getBean(JudgingAssignmentRepository::class.java),
                context.getBean(UserRepository::class.java), context.getBean(CompetitionResultRepository::class.java),
            )
            val transaction = TransactionTemplate(context.getBean(PlatformTransactionManager::class.java))
            val competitionUuid = UUID.fromString(competitionId)
            val ownerUuid = UUID.fromString(ownerId)
            val nextRound = JudgingRoundWrite(UUID.fromString(siteId), JudgingStage.CATEGORY_FINAL, "Final", listOf(UUID.fromString(entryId)))
            transaction.executeWithoutResult {
                val failure = assertThrows(ResponseStatusException::class.java) {
                    service.createRound(competitionUuid, ownerUuid, nextRound)
                }
                assertEquals(409, failure.statusCode.value())
            }
            val secondEntryId = UUID.randomUUID().toString()
            jdbc.update("""INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, guideline_name, version_label, category_number, category_name, style_code, style_name, beverage_type)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                secondEntryId, competitionId, brewerId, "Second", UUID.randomUUID().toString(), versionId, "Guideline", "2025", 1, "Category", "1A", "Style", "BEER")
            jdbc.update("INSERT INTO judging_round_entries VALUES (?, ?)", roundId, secondEntryId)
            jdbc.update("INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(), entryId, otherId, roundId, 42)
            jdbc.update("UPDATE judging_rounds SET closed = TRUE WHERE id = ?", roundId)
            transaction.executeWithoutResult {
                val failure = assertThrows(ResponseStatusException::class.java) {
                    service.createRound(competitionUuid, ownerUuid, nextRound)
                }
                assertEquals(409, failure.statusCode.value())
            }
            jdbc.update("INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(), secondEntryId, otherId, roundId, 48)
            var finalId: UUID? = null
            transaction.executeWithoutResult {
                val final = service.createRound(competitionUuid, ownerUuid, nextRound)
                assertEquals(listOf(UUID.fromString(entryId)), final.entryIds)
                finalId = final.id
            }
            transaction.executeWithoutResult {
                val failure = assertThrows(ResponseStatusException::class.java) {
                    service.createRound(competitionUuid, ownerUuid,
                        JudgingRoundWrite(UUID.fromString(siteId), JudgingStage.OVERALL_FINAL, "Overall", listOf(UUID.fromString(entryId))))
                }
                assertEquals(409, failure.statusCode.value())
            }
            jdbc.update("INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(), entryId, otherId, finalId.toString(), 44)
            jdbc.update("UPDATE judging_rounds SET closed = TRUE WHERE id = ?", finalId.toString())
            transaction.executeWithoutResult {
                val overall = service.createRound(competitionUuid, ownerUuid,
                    JudgingRoundWrite(UUID.fromString(siteId), JudgingStage.OVERALL_FINAL, "Overall", listOf(UUID.fromString(entryId))))
                assertEquals(listOf(UUID.fromString(entryId)), overall.entryIds)
            }

            val combinations = listOf(
                listOf(JudgingStage.PRELIMINARY), listOf(JudgingStage.CATEGORY_FINAL), listOf(JudgingStage.OVERALL_FINAL),
                listOf(JudgingStage.PRELIMINARY, JudgingStage.CATEGORY_FINAL),
                listOf(JudgingStage.PRELIMINARY, JudgingStage.OVERALL_FINAL),
                listOf(JudgingStage.CATEGORY_FINAL, JudgingStage.OVERALL_FINAL), JudgingStage.entries.toList(),
            )
            combinations.forEach { stages ->
                val comp = UUID.randomUUID()
                val site = UUID.randomUUID()
                val ids = listOf(UUID.randomUUID(), UUID.randomUUID())
                jdbc.update("INSERT INTO competitions (id, organizer_id, name, judging_stages, preliminary_advances, category_final_advances, judging_started) VALUES (?, ?, ?, ?, 1, 1, FALSE)",
                    comp.toString(), ownerId, "Stages", stages.joinToString(","))
                jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)", site.toString(), comp.toString(), versionId, 1, "Site")
                ids.forEach { entry ->
                    jdbc.update("""INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, guideline_name, version_label, category_number, category_name, style_code, style_name, beverage_type)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                        entry.toString(), comp.toString(), brewerId, "Entry", UUID.randomUUID().toString(), versionId, "Guideline", "2025", 1, "Category", "1A", "Style", "BEER")
                }
                JudgingStage.entries.filterNot(stages::contains).firstOrNull()?.let { missing ->
                    transaction.executeWithoutResult {
                        assertEquals(422, assertThrows(ResponseStatusException::class.java) {
                            service.createRound(comp, ownerUuid, JudgingRoundWrite(site, missing, "Absent", ids))
                        }.statusCode.value())
                    }
                }
                stages.forEachIndexed { index, stage ->
                    val chosen = if (index == 0) ids else ids.take(1)
                    if (index == 0 && stage != JudgingStage.PRELIMINARY) {
                        transaction.executeWithoutResult {
                            assertEquals(422, assertThrows(ResponseStatusException::class.java) {
                                service.createRound(comp, ownerUuid, JudgingRoundWrite(site, stage, "Incomplete", ids.take(1)))
                            }.statusCode.value())
                        }
                    }
                    val created = transaction.execute {
                        service.createRound(comp, ownerUuid, JudgingRoundWrite(site, stage, stage.name, chosen))
                    }!!
                    chosen.forEach { entry ->
                        jdbc.update("INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                            UUID.randomUUID().toString(), entry.toString(), otherId, created.id.toString(), 40)
                    }
                    transaction.executeWithoutResult { service.closeRound(comp, ownerUuid, created.id) }
                }
                assertEquals(stages, plan.rounds(comp).map { it.stage })
                assertEquals(true, plan.rounds(comp).all { it.closed })
            }

            val disqualificationCompetition = UUID.randomUUID()
            val disqualificationSite = UUID.randomUUID()
            val disqualifiedEntry = UUID.randomUUID()
            jdbc.update("INSERT INTO competitions (id, organizer_id, name, judging_stages, preliminary_advances, category_final_advances, judging_started) VALUES (?, ?, ?, ?, 1, 1, FALSE)",
                disqualificationCompetition.toString(), ownerId, "Disqualification", "CATEGORY_FINAL")
            jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)", disqualificationSite.toString(), disqualificationCompetition.toString(), versionId, 1, "Site")
            jdbc.update("""INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, guideline_name, version_label, category_number, category_name, style_code, style_name, beverage_type)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                disqualifiedEntry.toString(), disqualificationCompetition.toString(), brewerId, "Entry", UUID.randomUUID().toString(), versionId, "Guideline", "2025", 1, "Category", "1A", "Style", "BEER")
            val disqualificationBase = "/api/v1/competitions/$disqualificationCompetition"
            val disqualificationPath = "$disqualificationBase/judging/entries/$disqualifiedEntry/disqualification"
            fun putDisqualification(session: MockHttpSession, comment: String) = mvc.perform(
                put(disqualificationPath).session(session).header("X-CSRF-TOKEN", csrf(session))
                    .contentType("application/json").content("""{"comment":"$comment"}"""),
            ).andReturn().response.status
            fun undoDisqualification(session: MockHttpSession) = mvc.perform(
                delete(disqualificationPath).session(session).header("X-CSRF-TOKEN", csrf(session)),
            ).andReturn().response.status
            assertEquals(403, putDisqualification(other, "No"))
            assertEquals(403, putDisqualification(brewer, "No"))
            assertEquals(400, putDisqualification(owner, "  "))
            assertEquals(204, putDisqualification(owner, "  Mangler etikett  "))
            val ownEntries = mvc.perform(get("$disqualificationBase/entries").session(brewer)).andReturn().response
            assertEquals("Mangler etikett", mapper.readTree(ownEntries.contentAsByteArray).get(0).required("disqualificationComment").asString())
            val anotherEntries = mvc.perform(get("$disqualificationBase/entries").session(other)).andReturn().response
            assertEquals(0, mapper.readTree(anotherEntries.contentAsByteArray).size())
            val organizerView = mvc.perform(get("$disqualificationBase/judging").session(owner)).andReturn().response
            assertEquals("Mangler etikett", mapper.readTree(organizerView.contentAsByteArray).required("entries").get(0).required("disqualificationComment").asString())
            assertEquals(403, mvc.perform(get("$disqualificationBase/judging").session(brewer)).andReturn().response.status)
            transaction.executeWithoutResult {
                assertEquals(422, assertThrows(ResponseStatusException::class.java) {
                    service.createRound(disqualificationCompetition, ownerUuid,
                        JudgingRoundWrite(disqualificationSite, JudgingStage.CATEGORY_FINAL, "Final", listOf(disqualifiedEntry)))
                }.statusCode.value())
            }
            assertEquals(204, undoDisqualification(owner))
            val profile = """{"first_name":"Test","last_name":"User","address":"Gate 1","zip":"0001","city":"Oslo","phone":"12345678","email":"brewer@example.test","brewery_name":"  Mitt bryggeri  "}"""
            assertEquals(204, mvc.perform(put("$auth/me").session(brewer).header("X-CSRF-TOKEN", csrf(brewer))
                .contentType("application/json").content(profile)).andReturn().response.status)
            val updatedProfile = mapper.readTree(mvc.perform(get("$auth/me").session(brewer)).andReturn().response.contentAsByteArray)
            assertEquals("Mitt bryggeri", updatedProfile.required("profile").required("brewery_name").asString())
            val sheetAssignment = UUID.randomUUID()
            jdbc.update("INSERT INTO judging_assignments (id, entry_id, judge_id, score) VALUES (?, ?, ?, ?)",
                sheetAssignment.toString(), disqualifiedEntry.toString(), otherId, 45)
            val criterion = JudgeCriterion(BigDecimal("5"), "Test comment")
            transaction.executeWithoutResult {
                val assignment = context.getBean(JudgingAssignmentRepository::class.java).findById(sheetAssignment).orElseThrow()
                assignment.sheet = CompletedJudgeSheet(
                    JudgeSheet(JudgeQualification.BJCP, SampleContainer.CAN, SampleFill.NORMAL, null,
                        criterion, criterion, SampleColor.AMBER, SampleClarity.CLEAR, false,
                        criterion, criterion, SampleBody.MEDIUM, SampleCarbonation.HIGH),
                    LocalDate.of(2026, 11, 25),
                )
            }
            assertEquals(204, mvc.perform(post("$disqualificationBase/results/publish").session(owner)
                .header("X-CSRF-TOKEN", csrf(owner))).andReturn().response.status)
            fun pdfText(path: String, session: MockHttpSession, language: String, header: String): String {
                val response = mvc.perform(get(path).session(session).param("lang", language)
                    .header("Accept-Language", header)).andReturn().response
                assertEquals(200, response.status)
                assertEquals("application/pdf", response.contentType)
                return Loader.loadPDF(response.contentAsByteArray).use { PDFTextStripper().getText(it) }
            }
            val ownPdf = "$disqualificationBase/results/$disqualifiedEntry/judge-sheets.pdf"
            val allPdf = "$disqualificationBase/results/judge-sheets.pdf"
            assertEquals(true, pdfText(ownPdf, brewer, "en", "nb-NO").contains("Judging sheet"))
            assertEquals(true, pdfText(allPdf, owner, "en", "nb-NO").contains("Judging sheet"))
            assertEquals(true, pdfText(ownPdf, brewer, "nb", "en-GB").contains("25.11.2026"))
            val headerPdf = mvc.perform(get(ownPdf).session(brewer).header("Accept-Language", "en-GB")).andReturn().response
            assertEquals(200, headerPdf.status)
            assertEquals(true, Loader.loadPDF(headerPdf.contentAsByteArray).use { PDFTextStripper().getText(it) }.contains("Judging sheet"))
            assertEquals(403, mvc.perform(get(allPdf).session(brewer).param("lang", "en")).andReturn().response.status)
            assertEquals(400, mvc.perform(get(ownPdf).session(brewer).param("lang", "fr")).andReturn().response.status)
            fun publishedResults() = mapper.readTree(
                mvc.perform(get("$disqualificationBase/results").session(brewer)).andReturn().response.contentAsByteArray,
            ).required("results")
            assertEquals("Mitt bryggeri", publishedResults().get(0).required("breweryName").asString())
            val withoutBrewery = profile.replace("  Mitt bryggeri  ", "  ")
            assertEquals(204, mvc.perform(put("$auth/me").session(brewer).header("X-CSRF-TOKEN", csrf(brewer))
                .contentType("application/json").content(withoutBrewery)).andReturn().response.status)
            assertEquals("Mitt bryggeri", publishedResults().get(0).required("breweryName").asString())
            val preview = mapper.readTree(mvc.perform(get("$disqualificationBase/results/preview").session(owner))
                .andReturn().response.contentAsByteArray)
            assertEquals("Test User", preview.required("results").get(0).required("breweryName").asString())
            assertEquals(204, putDisqualification(owner, "Ikke tillatt"))
            assertEquals(0, publishedResults().size())
            assertEquals(204, undoDisqualification(owner))
            assertEquals("Mitt bryggeri", publishedResults().get(0).required("breweryName").asString())
            val withdrawnEntry = UUID.randomUUID()
            jdbc.update("""INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, guideline_name, version_label, category_number, category_name, style_code, style_name, beverage_type)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                withdrawnEntry.toString(), disqualificationCompetition.toString(), brewerId, "Withdrawn", UUID.randomUUID().toString(), versionId, "Guideline", "2025", 1, "Category", "1A", "Style", "BEER")
            jdbc.update("INSERT INTO judging_assignments (id, entry_id, judge_id, score) VALUES (?, ?, ?, ?)",
                UUID.randomUUID().toString(), withdrawnEntry.toString(), otherId, 44)
            assertEquals(204, mvc.perform(post("$disqualificationBase/results/publish").session(owner)
                .header("X-CSRF-TOKEN", csrf(owner))).andReturn().response.status)
            assertEquals(204, mvc.perform(put("$disqualificationBase/judging/entries/$withdrawnEntry/disqualification")
                .session(owner).header("X-CSRF-TOKEN", csrf(owner)).contentType("application/json")
                .content("""{"comment":"Withdrawn"}""")).andReturn().response.status)
            jdbc.update("DELETE FROM judging_assignments WHERE entry_id = ?", withdrawnEntry.toString())
            jdbc.update("DELETE FROM beer_entries WHERE id = ?", withdrawnEntry.toString())
            assertEquals(1, publishedResults().size())
            assertEquals(disqualifiedEntry.toString(), publishedResults().get(0).required("entryId").asString())
            val excluded = UUID.randomUUID()
            jdbc.update("""INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, guideline_name, version_label, category_number, category_name, style_code, style_name, beverage_type)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                excluded.toString(), disqualificationCompetition.toString(), brewerId, "Excluded", UUID.randomUUID().toString(), versionId, "Guideline", "2025", 1, "Category", "1A", "Style", "BEER")
            assertEquals(204, mvc.perform(put("$disqualificationBase/judging/entries/$excluded/disqualification")
                .session(owner).header("X-CSRF-TOKEN", csrf(owner)).contentType("application/json")
                .content("""{"comment":"Not eligible"}""")).andReturn().response.status)
            val filteredPreview = mapper.readTree(mvc.perform(get("$disqualificationBase/results/preview").session(owner))
                .andReturn().response.contentAsByteArray)
            assertEquals(0, filteredPreview.required("unscoredEntries").asInt())
            val created = transaction.execute {
                service.createRound(disqualificationCompetition, ownerUuid,
                    JudgingRoundWrite(disqualificationSite, JudgingStage.CATEGORY_FINAL, "Final", listOf(disqualifiedEntry)))
            }!!
            assertEquals(409, putDisqualification(owner, "For sent"))
            transaction.executeWithoutResult { service.deleteRound(disqualificationCompetition, ownerUuid, created.id) }
            assertEquals(409, putDisqualification(owner, "Fortsatt for sent"))
            assertEquals(409, undoDisqualification(owner))

            val judgeDisqualificationCompetition = UUID.randomUUID()
            val judgeDisqualificationSite = UUID.randomUUID()
            val judgeDisqualificationEntry = UUID.randomUUID()
            val judgeDisqualificationAssignment = UUID.randomUUID()
            jdbc.update("INSERT INTO competitions (id, organizer_id, name, judging_stages, preliminary_advances, category_final_advances, judging_started) VALUES (?, ?, ?, ?, 1, 1, FALSE)",
                judgeDisqualificationCompetition.toString(), ownerId, "Judge disqualification", "PRELIMINARY,CATEGORY_FINAL,OVERALL_FINAL")
            jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)",
                judgeDisqualificationSite.toString(), judgeDisqualificationCompetition.toString(), versionId, 1, "Site")
            jdbc.update("INSERT INTO judging_site_judges VALUES (?, ?)", judgeDisqualificationSite.toString(), otherId)
            jdbc.update("""INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id, guideline_name, version_label, category_number, category_name, style_code, style_name, beverage_type)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                judgeDisqualificationEntry.toString(), judgeDisqualificationCompetition.toString(), brewerId, "Entry", UUID.randomUUID().toString(), versionId, "Guideline", "2025", 1, "Category", "1A", "Style", "BEER")
            val judgeRound = transaction.execute {
                service.createRound(judgeDisqualificationCompetition, ownerUuid,
                    JudgingRoundWrite(judgeDisqualificationSite, JudgingStage.PRELIMINARY, "Preliminary", listOf(judgeDisqualificationEntry)))
            }!!
            jdbc.update("INSERT INTO judging_assignments (id, entry_id, judge_id, round_id) VALUES (?, ?, ?, ?)",
                judgeDisqualificationAssignment.toString(), judgeDisqualificationEntry.toString(), otherId, judgeRound.id.toString())
            val judgeDisqualificationBase = "/api/v1/competitions/$judgeDisqualificationCompetition"
            val judgeDisqualificationPath =
                "$judgeDisqualificationBase/judge-assignments/$judgeDisqualificationAssignment/disqualification"
            fun judgeDisqualify(session: MockHttpSession, comment: String) = mvc.perform(
                put(judgeDisqualificationPath).session(session).header("X-CSRF-TOKEN", csrf(session))
                    .contentType("application/json").content("""{"comment":"$comment"}"""),
            ).andReturn().response.status
            assertEquals(403, judgeDisqualify(owner, "Organizer cannot use judge endpoint"))
            assertEquals(400, judgeDisqualify(other, "  "))
            assertEquals(1, mapper.readTree(mvc.perform(get("$judgeDisqualificationBase/judge-assignments").session(other))
                .andReturn().response.contentAsByteArray).size())
            assertEquals(204, judgeDisqualify(other, "  Damaged seal  "))
            val judgeAssignments = mvc.perform(get("$judgeDisqualificationBase/judge-assignments").session(other))
                .andReturn().response
            assertEquals(0, mapper.readTree(judgeAssignments.contentAsByteArray).size())
            assertEquals(409, mvc.perform(put("$judgeDisqualificationBase/judge-assignments/$judgeDisqualificationAssignment")
                .session(other).header("X-CSRF-TOKEN", csrf(other)).contentType("application/json").content("{}"))
                .andReturn().response.status)
            transaction.executeWithoutResult { service.closeRound(judgeDisqualificationCompetition, ownerUuid, judgeRound.id) }
            assertEquals(409, judgeDisqualify(other, "After close"))
        }
    }
}
