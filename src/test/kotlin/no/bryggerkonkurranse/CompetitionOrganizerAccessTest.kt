package no.bryggerkonkurranse

import jakarta.servlet.Filter
import no.bryggerkonkurranse.model.CompletedJudgeSheet
import no.bryggerkonkurranse.model.JudgeCriterion
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.JudgeSheet
import no.bryggerkonkurranse.model.JudgingPanelAssignment
import no.bryggerkonkurranse.model.JudgingPanelWrite
import no.bryggerkonkurranse.model.JudgingRoundWrite
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.SampleBody
import no.bryggerkonkurranse.model.SampleCarbonation
import no.bryggerkonkurranse.model.SampleClarity
import no.bryggerkonkurranse.model.SampleColor
import no.bryggerkonkurranse.model.SampleContainer
import no.bryggerkonkurranse.model.SampleFill
import no.bryggerkonkurranse.repository.BeerEntryRepository
import no.bryggerkonkurranse.repository.CompetitionJudgeNumberRepository
import no.bryggerkonkurranse.repository.JudgingAssignmentRepository
import no.bryggerkonkurranse.repository.JudgingPanelRepository
import no.bryggerkonkurranse.repository.JudgingRoundCommandRepository
import no.bryggerkonkurranse.repository.JudgingRoundDetailsRepository
import no.bryggerkonkurranse.repository.JudgingRoundInfoRepository
import no.bryggerkonkurranse.repository.JudgingSiteCommandRepository
import no.bryggerkonkurranse.repository.JudgingSiteRepository
import no.bryggerkonkurranse.service.CompetitionAccessService
import no.bryggerkonkurranse.service.CompetitionStatusPolicy
import no.bryggerkonkurranse.service.JudgingRoundClosingService
import no.bryggerkonkurranse.service.JudgingRoundDeletionService
import no.bryggerkonkurranse.service.JudgingRoundService
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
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
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class CompetitionOrganizerAccessTest {
    @Test
    fun `only owner and admin manage organizers while assigned organizers manage judging`() {
        startTestApplication("organizer-access").use { context ->
            val mvc =
                MockMvcBuilders
                    .webAppContextSetup(context as WebApplicationContext)
                    .addFilter<DefaultMockMvcBuilder>(context.getBean("springSecurityFilterChain", Filter::class.java), "/*")
                    .build()
            val jdbc = context.getBean(JdbcTemplate::class.java)
            val mapper = context.getBean(ObjectMapper::class.java)
            jdbc.execute("CREATE TABLE registration_state (id CHAR(36) PRIMARY KEY, first_user_created BOOLEAN NOT NULL)")
            jdbc.update("INSERT INTO registration_state VALUES ('00000000-0000-0000-0000-000000000001', FALSE)")
            jdbc.execute("CREATE TABLE style_guideline_settings (id CHAR(36) PRIMARY KEY, default_guideline_id CHAR(36))")
            jdbc.execute("CREATE TABLE profile_pictures (user_id CHAR(36) PRIMARY KEY, revision CHAR(36), content BLOB)")
            jdbc.execute(
                "CREATE TABLE judging_sites (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), version_id CHAR(36), category_number INT, name VARCHAR(160))",
            )
            jdbc.execute("CREATE TABLE judging_site_judges (site_id CHAR(36), judge_id CHAR(36))")
            jdbc.execute(
                "CREATE TABLE judging_rounds (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), site_id CHAR(36), stage VARCHAR(20), name VARCHAR(160), closed BOOLEAN DEFAULT FALSE, panel_managed BOOLEAN DEFAULT FALSE NOT NULL, panel_id CHAR(36))",
            )
            jdbc.execute(
                "CREATE TABLE judging_panels (id CHAR(36) PRIMARY KEY, competition_id CHAR(36), site_id CHAR(36), name VARCHAR(160))",
            )
            jdbc.execute(
                """CREATE TABLE judging_panel_members (
                panel_id CHAR(36) REFERENCES judging_panels(id) ON DELETE CASCADE, judge_id CHAR(36), member_position INT,
                PRIMARY KEY (panel_id, judge_id)
            )""",
            )
            jdbc.execute(
                """CREATE TABLE judging_round_panel_members (
                round_id CHAR(36) REFERENCES judging_rounds(id) ON DELETE CASCADE, judge_id CHAR(36), member_position INT,
                PRIMARY KEY (round_id, judge_id)
            )""",
            )
            jdbc.execute("CREATE TABLE judging_round_entries (competition_id CHAR(36), round_id CHAR(36), entry_id CHAR(36))")
            jdbc.execute(
                """CREATE TABLE competition_judge_numbers (
                competition_id CHAR(36), judge_id CHAR(36), judge_number INT, PRIMARY KEY (competition_id, judge_id),
                UNIQUE (competition_id, judge_number))""",
            )
            val auth = "/api/v1/auth"

            fun csrf(session: MockHttpSession): String =
                mapper
                    .readTree(
                        mvc
                            .perform(get("$auth/csrf").session(session))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).required("token")
                    .asString()

            fun register(email: String): MockHttpSession {
                val guest = MockHttpSession()
                val body =
                    """
                    {"password":"test-password","profile":{"first_name":"Test","last_name":"User","address":"Gate 1",
                    "zip":"0001","city":"Oslo","phone":"+47 12345678","email":"$email"}}
                    """.trimIndent()
                assertEquals(
                    201,
                    mvc
                        .perform(
                            post("$auth/register")
                                .session(guest)
                                .header("X-CSRF-TOKEN", csrf(guest))
                                .contentType("application/json")
                                .content(body),
                        ).andReturn()
                        .response.status,
                )
                val session = MockHttpSession()
                val login =
                    mvc
                        .perform(
                            post("$auth/login")
                                .session(session)
                                .header("X-CSRF-TOKEN", csrf(session))
                                .param("email", email)
                                .param("password", "test-password"),
                        ).andReturn()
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
            val adminId = id("admin@example.test")
            val organizationId = UUID.randomUUID().toString()
            jdbc
                .update(
                    "INSERT INTO organizations (id, name, organization_number, locked) VALUES (?, 'Demo organization', '222222222', FALSE)",
                    organizationId,
                )

            fun grantRole(
                userId: String,
                role: String,
            ) {
                jdbc
                    .update(
                        "DELETE FROM organization_memberships WHERE organization_id = ? AND user_id = ? AND role = ?",
                        organizationId,
                        userId,
                        role,
                    )
                jdbc
                    .update(
                        "INSERT INTO organization_memberships (id, organization_id, user_id, role) VALUES (?, ?, ?, ?)",
                        UUID.randomUUID().toString(),
                        organizationId,
                        userId,
                        role,
                    )
            }

            fun removeRole(
                userId: String,
                role: String,
            ) {
                jdbc
                    .update(
                        "DELETE FROM organization_memberships WHERE organization_id = ? AND user_id = ? AND role = ?",
                        organizationId,
                        userId,
                        role,
                    )
            }
            listOf(ownerId, assignedId, otherId).forEach { grantRole(it, "ORGANIZER") }
            grantRole(adminId, "ADMIN")
            listOf(ownerId, assignedId).forEach {
                jdbc.update("DELETE FROM user_roles WHERE user_id = ? AND role = 'BREWER'", it)
            }
            jdbc
                .update(
                    "INSERT INTO organization_memberships (id, organization_id, user_id, role) VALUES (?, ?, ?, NULL)",
                    UUID.randomUUID().toString(),
                    organizationId,
                    brewerId,
                )
            grantRole(otherId, "JUDGE")
            val competitionId = UUID.randomUUID().toString()
            val otherCompetitionId = UUID.randomUUID().toString()
            val versionId = UUID.randomUUID().toString()
            val guidelineId = UUID.randomUUID().toString()
            val categoryId = UUID.randomUUID().toString()
            val styleId = UUID.randomUUID().toString()
            jdbc.update("INSERT INTO style_guidelines (id, name, beverage_type) VALUES (?, 'Guideline', 'BEER')", guidelineId)
            jdbc.update("INSERT INTO style_guideline_versions (id, guideline_id, label) VALUES (?, ?, '2025')", versionId, guidelineId)
            jdbc.update(
                "INSERT INTO style_categories (id, version_id, category_number, name) VALUES (?, ?, 1, 'Category')",
                categoryId,
                versionId,
            )
            jdbc.update(
                "INSERT INTO beer_styles (id, category_id, version_id, style_code, name) VALUES (?, ?, ?, 'A', 'Style')",
                styleId,
                categoryId,
                versionId,
            )
            val entryId = UUID.randomUUID().toString()
            val siteId = UUID.randomUUID().toString()
            val roundId = UUID.randomUUID().toString()

            fun insertCompetition(
                id: String,
                organizerId: String,
                name: String,
                stages: List<JudgingStage> = JudgingStage.entries,
            ) {
                jdbc.update(
                    "INSERT INTO competitions (id, organizer_id, organization_id, name, status, judging_started, share_category_reviews, show_judge_names, open_to_all_brewers) VALUES (?, ?, ?, ?, 'PLANNING', FALSE, FALSE, FALSE, FALSE)",
                    id,
                    organizerId,
                    organizationId,
                    name,
                )
                jdbc.update("INSERT INTO competition_judge_numbers (competition_id, judge_id, judge_number) VALUES (?, ?, 1)", id, otherId)
                JudgingStage.entries.forEach { stage ->
                    val position = stages.indexOf(stage).takeIf { it >= 0 }?.plus(1)
                    val advanceCount = if (stage == JudgingStage.OVERALL_FINAL) null else 1
                    jdbc.update(
                        "INSERT INTO competition_judging_stages (competition_id, stage, stage_position, advance_count) VALUES (?, ?, ?, ?)",
                        id,
                        stage.name,
                        position,
                        advanceCount,
                    )
                }
            }
            insertCompetition(competitionId, ownerId, "Competition")
            insertCompetition(otherCompetitionId, otherId, "Other competition")
            jdbc.update(
                """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                VALUES (?, ?, ?, ?, ?, ?)""",
                entryId,
                competitionId,
                brewerId,
                "Entry",
                styleId,
                versionId,
            )
            jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)", siteId, competitionId, versionId, 1, "Site")
            jdbc.update("INSERT INTO judging_site_judges VALUES (?, ?)", siteId, otherId)
            jdbc.update(
                "INSERT INTO judging_rounds (id, competition_id, site_id, stage, name) VALUES (?, ?, ?, ?, ?)",
                roundId,
                competitionId,
                siteId,
                "PRELIMINARY",
                "Round",
            )
            jdbc
                .update(
                    "INSERT INTO judging_round_entries (competition_id, round_id, entry_id) VALUES (?, ?, ?)",
                    competitionId,
                    roundId,
                    entryId,
                )
            val entryRepository = context.getBean(BeerEntryRepository::class.java)
            assertTrue(entryRepository.entryIsScheduled(UUID.fromString(entryId)))
            assertFalse(entryRepository.entryIsScheduled(UUID.randomUUID()))

            val roundInfoRepository = context.getBean(JudgingRoundInfoRepository::class.java)
            val initialRoundPolicy = roundInfoRepository.roundPolicy(UUID.fromString(competitionId), UUID.fromString(roundId))
            assertEquals(false, initialRoundPolicy?.closed)
            assertEquals(false, initialRoundPolicy?.panelManaged)
            assertEquals(false, initialRoundPolicy?.hasScoredAssignments)

            val assignmentRepository = context.getBean(JudgingAssignmentRepository::class.java)
            assertTrue(
                assignmentRepository.findJudgeIdsAssignedToOpenRounds(UUID.fromString(competitionId), UUID.fromString(siteId)).isEmpty(),
            )
            val base = "/api/v1/competitions/$competitionId"

            fun getStatus(
                session: MockHttpSession,
                path: String,
            ) = mvc
                .perform(get("$base$path").session(session))
                .andReturn()
                .response.status

            fun write(
                session: MockHttpSession,
                path: String,
                body: String,
            ) = mvc
                .perform(
                    put("$base$path")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrf(session))
                        .contentType("application/json")
                        .content(body),
                ).andReturn()
                .response.status
            val osloToday = LocalDate.now(ZoneId.of("Europe/Oslo"))
            val entryWrite = """{"name":"Entry","styleId":"$styleId"}"""
            jdbc.update("UPDATE competitions SET status = 'REGISTRATION' WHERE id = ?", competitionId)
            val withdrawableEntry = UUID.randomUUID().toString()
            jdbc.update(
                """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                VALUES (?, ?, ?, ?, ?, ?)""",
                withdrawableEntry,
                competitionId,
                brewerId,
                "Withdrawable entry",
                styleId,
                versionId,
            )

            fun withdrawEntry() =
                mvc
                    .perform(
                        delete("$base/entries/$withdrawableEntry")
                            .session(brewer)
                            .header("X-CSRF-TOKEN", csrf(brewer)),
                    ).andReturn()
                    .response.status
            jdbc.update("UPDATE competitions SET registration_deadline = ? WHERE id = ?", osloToday.minusDays(1), competitionId)
            assertEquals(409, write(brewer, "/entries/$entryId", entryWrite))
            assertEquals(409, withdrawEntry())
            assertEquals(
                409,
                mvc
                    .perform(
                        post("$base/entries")
                            .session(brewer)
                            .header("X-CSRF-TOKEN", csrf(brewer))
                            .contentType("application/json")
                            .content(entryWrite),
                    ).andReturn()
                    .response.status,
            )
            jdbc.update("UPDATE competitions SET registration_deadline = ? WHERE id = ?", osloToday, competitionId)
            assertEquals(200, write(brewer, "/entries/$entryId", entryWrite))
            assertEquals(204, withdrawEntry())
            jdbc.update("UPDATE competitions SET registration_deadline = NULL WHERE id = ?", competitionId)
            jdbc.update("UPDATE competitions SET status = 'PLANNING' WHERE id = ?", competitionId)
            val otherCategoryId = UUID.randomUUID().toString()
            val otherStyleId = UUID.randomUUID().toString()
            jdbc.update(
                "INSERT INTO style_categories (id, version_id, category_number, name) VALUES (?, ?, 2, 'Other category')",
                otherCategoryId,
                versionId,
            )
            jdbc.update(
                "INSERT INTO beer_styles (id, category_id, version_id, style_code, name) VALUES (?, ?, ?, 'A', 'Other style')",
                otherStyleId,
                otherCategoryId,
                versionId,
            )

            fun restrictCategories(numbers: String) =
                write(
                    owner,
                    "",
                    """{
                "name":"Competition","styleVersionIds":["$versionId"],
                "styleCategorySelections":[{"versionId":"$versionId","categoryNumbers":$numbers}]
            }""",
                )
            assertEquals(400, restrictCategories("[99]"))
            assertEquals(409, restrictCategories("[2]"))
            assertEquals(200, restrictCategories("[1]"))
            val availableStyles =
                mapper
                    .readTree(
                        mvc
                            .perform(get("$base/entries/styles").session(brewer))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).toList()
                    .map { it.required("styleId").asString() }
            assertEquals(listOf(styleId), availableStyles)
            jdbc.update("UPDATE competitions SET status = 'REGISTRATION' WHERE id = ?", competitionId)
            assertEquals(
                422,
                mvc
                    .perform(
                        post("$base/entries")
                            .session(brewer)
                            .header("X-CSRF-TOKEN", csrf(brewer))
                            .contentType("application/json")
                            .content("""{"name":"Blocked","styleId":"$otherStyleId"}"""),
                    ).andReturn()
                    .response.status,
            )
            jdbc.update("UPDATE competitions SET status = 'PLANNING' WHERE id = ?", competitionId)
            assertEquals(
                200,
                write(owner, "", """{"name":"Competition","styleVersionIds":["$versionId"],"styleCategorySelections":[]}"""),
            )
            jdbc.update("UPDATE competitions SET status = 'REGISTRATION' WHERE id = ?", competitionId)
            assertEquals(
                2,
                mapper
                    .readTree(
                        mvc
                            .perform(get("$base/entries/styles").session(brewer))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).size(),
            )

            fun visibleIds(session: MockHttpSession): Set<String> {
                val response =
                    mvc.perform(get("/api/v1/competitions").param("organizationId", organizationId).session(session)).andReturn().response
                assertEquals(200, response.status)
                assertEquals("no-store", response.getHeader("Cache-Control"))
                return mapper
                    .readTree(response.contentAsByteArray)
                    .toList()
                    .map { it.required("id").asString() }
                    .toSet()
            }
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(owner))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(assigned))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(admin))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(other))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(brewer))
            val competitionPage =
                mvc
                    .perform(
                        get("/api/v1/competitions/page")
                            .param("organizationId", organizationId)
                            .param("page", "0")
                            .param("size", "1")
                            .param("sort", "name")
                            .param("direction", "desc")
                            .param("search", "Competition")
                            .session(owner),
                    ).andReturn()
                    .response
            assertEquals(200, competitionPage.status)
            assertEquals(2, mapper.readTree(competitionPage.contentAsByteArray).required("totalItems").asInt())
            assertEquals(1, mapper.readTree(competitionPage.contentAsByteArray).required("items").size())
            jdbc.update("DELETE FROM user_roles WHERE user_id = ? AND role = 'BREWER'", otherId)
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(other))
            removeRole(otherId, "JUDGE")
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(other))
            assertEquals(200, getStatus(other, ""))
            assertEquals(200, getStatus(other, "/results"))
            jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'BREWER')", otherId)
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(other))
            grantRole(otherId, "JUDGE")
            assertEquals(200, getStatus(assigned, ""))
            assertEquals(200, getStatus(assigned, "/results"))
            assertEquals(200, getStatus(brewer, ""))
            assertEquals(200, getStatus(other, ""))
            assertEquals(200, getStatus(owner, "/results"))
            assertEquals(
                200,
                mvc
                    .perform(get("/api/v1/competitions/$otherCompetitionId").session(owner))
                    .andReturn()
                    .response.status,
            )
            assertEquals(200, getStatus(owner, "/judging"))
            assertEquals(200, getStatus(admin, "/judging"))
            assertEquals(200, getStatus(assigned, "/judging"))
            assertEquals(200, getStatus(assigned, "/results/preview"))
            assertEquals(200, getStatus(assigned, "/organizers"))
            assertEquals(409, write(assigned, "", """{"name":"Changed"}"""))
            assertEquals(
                409,
                mvc
                    .perform(delete(base).session(assigned).header("X-CSRF-TOKEN", csrf(assigned)))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                409,
                mvc
                    .perform(
                        post("$base/results/publish").session(assigned).header("X-CSRF-TOKEN", csrf(assigned)),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(200, write(assigned, "/judging/sites/$siteId", """{"name":"Changed","judgeIds":[]}"""))
            assertEquals(200, getStatus(other, "/judging"))
            assertEquals(403, getStatus(brewer, "/judging"))
            jdbc.update("UPDATE competitions SET status = 'PLANNING' WHERE id = ?", competitionId)
            assertEquals(400, write(owner, "/organizers", """{"organizerIds":["$brewerId"]}"""))
            assertEquals(400, write(owner, "/organizers", """{"organizerIds":["$ownerId"]}"""))
            assertEquals(400, write(owner, "/organizers", """{"organizerIds":["${UUID.randomUUID()}"]}"""))
            assertEquals(400, write(owner, "/organizers", """{"organizerIds":["$assignedId","$assignedId"]}"""))
            assertEquals(204, write(owner, "/organizers", """{"organizerIds":["$assignedId"]}"""))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(assigned))
            val details = mvc.perform(get(base).session(assigned)).andReturn().response
            assertEquals(
                assignedId,
                mapper
                    .readTree(details.contentAsByteArray)
                    .required("coOrganizerIds")
                    .get(0)
                    .asString(),
            )
            val workspace = mvc.perform(get("$base/judging").session(assigned)).andReturn().response
            assertEquals(200, workspace.status)
            val data = mapper.readTree(workspace.contentAsByteArray)
            assertEquals(
                entryId,
                data
                    .required("entries")
                    .get(0)
                    .required("id")
                    .asString(),
            )
            assertEquals(
                roundId,
                data
                    .required("rounds")
                    .get(0)
                    .required("id")
                    .asString(),
            )
            assertEquals(
                otherId,
                data
                    .required("judges")
                    .get(0)
                    .required("id")
                    .asString(),
            )
            assertEquals(
                1,
                data
                    .required("judges")
                    .get(0)
                    .required("judgeNumber")
                    .asInt(),
            )
            jdbc.update("UPDATE app_users SET judge_active = FALSE WHERE id = ?", otherId)
            val workspaceWithoutInactive =
                mapper.readTree(
                    mvc
                        .perform(get("$base/judging").session(assigned))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(0, workspaceWithoutInactive.required("judges").size())
            assertEquals(
                422,
                mvc
                    .perform(
                        post("$base/judging")
                            .session(assigned)
                            .header("X-CSRF-TOKEN", csrf(assigned))
                            .contentType("application/json")
                            .content("""{"entryId":"$entryId","roundId":"$roundId","judgeId":"$otherId"}"""),
                    ).andReturn()
                    .response.status,
            )
            jdbc.update("UPDATE app_users SET judge_active = TRUE WHERE id = ?", otherId)

            fun invalidSite(language: String) =
                mvc
                    .perform(
                        put("$base/judging/sites/$siteId")
                            .session(assigned)
                            .header("X-CSRF-TOKEN", csrf(assigned))
                            .header("Accept-Language", language)
                            .contentType("application/json")
                            .content("""{"name":"Changed","judgeIds":["${UUID.randomUUID()}"]}"""),
                    ).andReturn()
                    .response
            assertEquals("Select users with the JUDGE role.", invalidSite("en-GB").errorMessage)
            assertEquals("Velg brukere med rollen JUDGE.", invalidSite("nb-NO").errorMessage)
            assertEquals(200, write(assigned, "/judging/sites/$siteId", """{"name":"Changed","judgeIds":["$otherId"]}"""))
            grantRole(assignedId, "JUDGE")
            jdbc.update("UPDATE app_users SET judge_active = FALSE WHERE id = ?", assignedId)
            assertEquals(
                422,
                write(
                    assigned,
                    "/judging/sites/$siteId",
                    """{"name":"Changed","judgeIds":["$otherId","$assignedId"]}""",
                ),
            )
            jdbc.update("UPDATE app_users SET judge_active = TRUE WHERE id = ?", assignedId)
            removeRole(assignedId, "JUDGE")
            assertEquals(422, write(assigned, "/judging/sites/$siteId", """{"name":"Changed","judgeIds":["$ownerId"]}"""))
            assertEquals(200, write(other, "/judging/sites/$siteId", """{"name":"Changed","judgeIds":[]}"""))
            assertEquals(200, getStatus(assigned, "/organizers"))
            assertEquals(204, write(assigned, "/organizers", """{"organizerIds":["$otherId"]}"""))
            assertEquals(204, write(admin, "/organizers", """{"organizerIds":["$assignedId","$otherId"]}"""))
            assertEquals(200, getStatus(other, "/judging"))
            removeRole(assignedId, "ORGANIZER")
            assertEquals(200, getStatus(assigned, "/judging"))
            val inactive = mvc.perform(get("$base/organizers").session(owner)).andReturn().response
            val candidates = mapper.readTree(inactive.contentAsByteArray).required("candidates").toList()
            assertEquals(false, candidates.single { it.required("id").asString() == assignedId }.required("active").asBoolean())
            grantRole(assignedId, "ORGANIZER")
            assertEquals(200, getStatus(assigned, "/judging"))
            assertEquals(204, write(owner, "/organizers", """{"organizerIds":["$otherId"]}"""))
            assertEquals(200, getStatus(assigned, "/judging"))
            assertEquals(setOf(competitionId, otherCompetitionId), visibleIds(assigned))
            assertEquals(200, getStatus(assigned, ""))
            assertEquals(200, getStatus(assigned, "/results"))
            assertEquals(204, write(admin, "/organizers", """{"organizerIds":[]}"""))
            assertEquals(200, getStatus(other, "/judging"))
            assertEquals(400, write(owner, "", """{"name":"Competition","judgingStages":[]}"""))
            assertEquals(400, write(owner, "", """{"name":"Competition","judgingStages":["OVERALL_FINAL","PRELIMINARY"]}"""))
            assertEquals(400, write(owner, "", """{"name":"Competition","preliminaryAdvances":0}"""))
            assertEquals(409, write(owner, "", """{"name":"Competition","judgingStages":["PRELIMINARY"]}"""))

            val judgingSiteRepository = context.getBean(JudgingSiteRepository::class.java)
            val judgingSiteCommands =
                object : JudgingSiteCommandRepository(jdbc, judgingSiteRepository) {
                    override fun syncSites(competitionId: UUID) = Unit
                }
            val panelRepository = context.getBean(JudgingPanelRepository::class.java)
            val roundCommands = context.getBean(JudgingRoundCommandRepository::class.java)
            val roundDetails = context.getBean(JudgingRoundDetailsRepository::class.java)
            val service =
                JudgingRoundService(
                    context.getBean(CompetitionAccessService::class.java),
                    context.getBean(CompetitionStatusPolicy::class.java),
                    roundCommands,
                    roundDetails,
                    judgingSiteRepository,
                    judgingSiteCommands,
                    context.getBean(no.bryggerkonkurranse.service.JudgingRoundValidator::class.java),
                    context.getBean(BeerEntryRepository::class.java),
                )
            val roundClosing =
                JudgingRoundClosingService(
                    context.getBean(CompetitionAccessService::class.java),
                    context.getBean(CompetitionStatusPolicy::class.java),
                    roundCommands,
                    roundDetails,
                    context.getBean(BeerEntryRepository::class.java),
                    context.getBean(JudgingAssignmentRepository::class.java),
                )
            val roundDeletion =
                JudgingRoundDeletionService(
                    context.getBean(CompetitionAccessService::class.java),
                    context.getBean(CompetitionStatusPolicy::class.java),
                    roundCommands,
                    roundInfoRepository,
                    judgingSiteCommands,
                )
            val transaction = TransactionTemplate(context.getBean(PlatformTransactionManager::class.java))
            val competitionUuid = UUID.fromString(competitionId)
            val ownerUuid = UUID.fromString(ownerId)
            val nextRound =
                JudgingRoundWrite(UUID.fromString(siteId), JudgingStage.CATEGORY_FINAL, "Final", listOf(UUID.fromString(entryId)))
            transaction.executeWithoutResult {
                val failure =
                    assertThrows(ResponseStatusException::class.java) {
                        service.createRound(competitionUuid, ownerUuid, nextRound)
                    }
                assertEquals(409, failure.statusCode.value())
            }
            val secondEntryId = UUID.randomUUID().toString()
            jdbc.update(
                """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                VALUES (?, ?, ?, ?, ?, ?)""",
                secondEntryId,
                competitionId,
                brewerId,
                "Second",
                styleId,
                versionId,
            )
            jdbc
                .update(
                    "INSERT INTO judging_round_entries (competition_id, round_id, entry_id) VALUES (?, ?, ?)",
                    competitionId,
                    roundId,
                    secondEntryId,
                )
            jdbc.update(
                "INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(),
                entryId,
                otherId,
                roundId,
                42,
            )
            assertEquals(
                setOf(otherId),
                assignmentRepository.findJudgeIdsAssignedToOpenRounds(UUID.fromString(competitionId), UUID.fromString(siteId)),
            )
            assertEquals(
                true,
                roundInfoRepository.roundPolicy(UUID.fromString(competitionId), UUID.fromString(roundId))?.hasScoredAssignments,
            )
            jdbc.update("UPDATE judging_rounds SET closed = TRUE WHERE id = ?", roundId)
            transaction.executeWithoutResult {
                val failure =
                    assertThrows(ResponseStatusException::class.java) {
                        service.createRound(competitionUuid, ownerUuid, nextRound)
                    }
                assertEquals(409, failure.statusCode.value())
            }
            jdbc.update(
                "INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(),
                secondEntryId,
                otherId,
                roundId,
                48,
            )
            var finalId: UUID? = null
            transaction.executeWithoutResult {
                (val id, val entryIds) = service.createRound(competitionUuid, ownerUuid, nextRound)
                assertEquals(listOf(UUID.fromString(entryId)), entryIds)
                finalId = id
            }
            transaction.executeWithoutResult {
                val failure =
                    assertThrows(ResponseStatusException::class.java) {
                        service.createRound(
                            competitionUuid,
                            ownerUuid,
                            JudgingRoundWrite(
                                UUID.fromString(siteId),
                                JudgingStage.OVERALL_FINAL,
                                "Overall",
                                listOf(UUID.fromString(entryId)),
                            ),
                        )
                    }
                assertEquals(409, failure.statusCode.value())
            }
            jdbc.update(
                "INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(),
                entryId,
                otherId,
                finalId.toString(),
                44,
            )
            jdbc.update("UPDATE judging_rounds SET closed = TRUE WHERE id = ?", finalId.toString())
            transaction.executeWithoutResult {
                val overall =
                    service.createRound(
                        competitionUuid,
                        ownerUuid,
                        JudgingRoundWrite(UUID.fromString(siteId), JudgingStage.OVERALL_FINAL, "Overall", listOf(UUID.fromString(entryId))),
                    )
                assertEquals(listOf(UUID.fromString(entryId)), overall.entryIds)
            }

            grantRole(assignedId, "JUDGE")
            val panelJudgeIds = listOf(UUID.fromString(otherId), UUID.fromString(assignedId))
            val combinations =
                listOf(
                    listOf(JudgingStage.PRELIMINARY),
                    listOf(JudgingStage.CATEGORY_FINAL),
                    listOf(JudgingStage.OVERALL_FINAL),
                    listOf(JudgingStage.PRELIMINARY, JudgingStage.CATEGORY_FINAL),
                    listOf(JudgingStage.PRELIMINARY, JudgingStage.OVERALL_FINAL),
                    listOf(JudgingStage.CATEGORY_FINAL, JudgingStage.OVERALL_FINAL),
                    JudgingStage.entries.toList(),
                )
            combinations.forEach { stages ->
                val comp = UUID.randomUUID()
                val site = UUID.randomUUID()
                val ids = listOf(UUID.randomUUID(), UUID.randomUUID())
                insertCompetition(comp.toString(), ownerId, "Stages", stages)
                jdbc.update("UPDATE competitions SET status = 'JUDGING' WHERE id = ?", comp.toString())
                jdbc.update("INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)", site.toString(), comp.toString(), versionId, 1, "Site")
                panelJudgeIds.forEach { judgeId ->
                    jdbc.update("INSERT INTO judging_site_judges VALUES (?, ?)", site.toString(), judgeId.toString())
                }
                ids.forEach { entry ->
                    jdbc.update(
                        """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                        VALUES (?, ?, ?, ?, ?, ?)""",
                        entry.toString(),
                        comp.toString(),
                        brewerId,
                        "Entry",
                        styleId,
                        versionId,
                    )
                }
                JudgingStage.entries.filterNot(stages::contains).firstOrNull()?.let { missing ->
                    transaction.executeWithoutResult {
                        assertEquals(
                            422,
                            assertThrows(ResponseStatusException::class.java) {
                                service.createRound(comp, ownerUuid, JudgingRoundWrite(site, missing, "Absent", ids))
                            }.statusCode.value(),
                        )
                    }
                }
                val panelPath = "/api/v1/competitions/$comp/judging/panels"
                val panelResponse =
                    mvc
                        .perform(
                            post(panelPath)
                                .session(owner)
                                .header("X-CSRF-TOKEN", csrf(owner))
                                .contentType("application/json")
                                .content(mapper.writeValueAsBytes(JudgingPanelWrite("Panel A", panelJudgeIds))),
                        ).andReturn()
                        .response
                assertEquals(201, panelResponse.status)
                val panelId = UUID.fromString(mapper.readTree(panelResponse.contentAsByteArray).required("id").asString())
                assertEquals("Panel A", panelRepository.panels(comp).single().name)
                stages.forEachIndexed { index, stage ->
                    val chosen = if (index == 0) ids else ids.take(1)
                    if (index == 0 && stage != JudgingStage.PRELIMINARY) {
                        transaction.executeWithoutResult {
                            assertEquals(
                                422,
                                assertThrows(ResponseStatusException::class.java) {
                                    service.createRound(comp, ownerUuid, JudgingRoundWrite(site, stage, "Incomplete", ids.take(1)))
                                }.statusCode.value(),
                            )
                        }
                    }
                    val created =
                        transaction.execute {
                            service.createRound(comp, ownerUuid, JudgingRoundWrite(site, stage, stage.name, chosen))
                        }

                    fun closeStatus() =
                        transaction.execute {
                            assertThrows(ResponseStatusException::class.java) {
                                roundClosing.closeRound(comp, ownerUuid, created.id)
                            }.statusCode.value()
                        }
                    assertEquals(409, closeStatus())
                    val assignmentPath = "/api/v1/competitions/$comp/judging/rounds/${created.id}/panel"

                    fun updatePanel(
                        session: MockHttpSession,
                        selectedPanel: UUID,
                    ) = mvc
                        .perform(
                            put(assignmentPath)
                                .session(session)
                                .header("X-CSRF-TOKEN", csrf(session))
                                .contentType("application/json")
                                .content(mapper.writeValueAsBytes(JudgingPanelAssignment(selectedPanel))),
                        ).andReturn()
                        .response.status
                    assertEquals(403, updatePanel(brewer, panelId))
                    assertEquals(404, updatePanel(owner, UUID.randomUUID()))
                    assertEquals(204, updatePanel(owner, panelId))
                    assertEquals(204, updatePanel(owner, panelId))
                    (val panelJudgeIds1 = panelJudgeIds, val panelId1 = panelId) = roundDetails.rounds(comp).single { it.id == created.id }
                    assertEquals(panelId, panelId1)
                    assertEquals(panelJudgeIds, panelJudgeIds1)
                    jdbc.update("DELETE FROM judging_panel_members WHERE panel_id = ? AND judge_id = ?", panelId.toString(), otherId)
                    assertEquals(panelJudgeIds.drop(1), panelRepository.panels(comp).single().judgeIds)
                    assertEquals(panelJudgeIds, roundDetails.rounds(comp).single { it.id == created.id }.panelJudgeIds)
                    jdbc.update(
                        "INSERT INTO judging_panel_members (panel_id, judge_id, member_position) VALUES (?, ?, 1)",
                        panelId.toString(),
                        otherId,
                    )
                    assertEquals(
                        mapOf(panelJudgeIds.first() to 1, panelJudgeIds.last() to 2),
                        context.getBean(CompetitionJudgeNumberRepository::class.java).judgeNumbers(comp),
                    )
                    assertEquals(
                        chosen.size * panelJudgeIds.size,
                        jdbc.queryForObject(
                            "SELECT COUNT(*) FROM judging_assignments WHERE round_id = ?",
                            Int::class.java,
                            created.id.toString(),
                        ),
                    )
                    jdbc.update(
                        "UPDATE judging_assignments SET score = 40 WHERE round_id = ? AND judge_id = ?",
                        created.id.toString(),
                        otherId,
                    )
                    assertEquals(409, closeStatus())
                    jdbc.update(
                        "UPDATE judging_assignments SET score = 42 WHERE round_id = ? AND judge_id = ?",
                        created.id.toString(),
                        assignedId,
                    )
                    transaction.executeWithoutResult { roundClosing.closeRound(comp, ownerUuid, created.id) }
                }
                assertEquals(stages, roundDetails.rounds(comp).map { it.stage })
                assertEquals(true, roundDetails.rounds(comp).all { it.closed })

                val panelDetailsPath = "$panelPath/$panelId"
                val updatedPanelResponse =
                    mvc
                        .perform(
                            put(panelDetailsPath)
                                .session(owner)
                                .header("X-CSRF-TOKEN", csrf(owner))
                                .contentType("application/json")
                                .content(mapper.writeValueAsBytes(JudgingPanelWrite("Panel A updated", panelJudgeIds))),
                        ).andReturn()
                        .response
                assertEquals(200, updatedPanelResponse.status)
                assertEquals("Panel A updated", panelRepository.panels(comp).single().name)
                assertEquals(
                    204,
                    mvc
                        .perform(
                            delete(panelDetailsPath).session(owner).header("X-CSRF-TOKEN", csrf(owner)),
                        ).andReturn()
                        .response.status,
                )
                assertEquals(emptyList<Any>(), panelRepository.panels(comp))
            }

            val automaticSiteCompetition = UUID.randomUUID()
            insertCompetition(automaticSiteCompetition.toString(), ownerId, "Automatic site")
            jdbc.update(
                "INSERT INTO competition_style_versions (competition_id, version_id) VALUES (?, ?)",
                automaticSiteCompetition.toString(),
                versionId,
            )
            jdbc.update(
                "INSERT INTO competition_style_categories (competition_id, version_id, category_number) VALUES (?, ?, 1)",
                automaticSiteCompetition.toString(),
                versionId,
            )
            val automaticPanelResponse =
                mvc
                    .perform(
                        post("/api/v1/competitions/$automaticSiteCompetition/judging/panels")
                            .session(owner)
                            .header("X-CSRF-TOKEN", csrf(owner))
                            .contentType("application/json")
                            .content(mapper.writeValueAsBytes(JudgingPanelWrite("Automatic panel", panelJudgeIds))),
                    ).andReturn()
                    .response
            assertEquals(201, automaticPanelResponse.status)
            val automaticPanel = mapper.readTree(automaticPanelResponse.contentAsByteArray)
            (val id, val judgeIds) = judgingSiteRepository.sites(automaticSiteCompetition).single()
            assertEquals(id.toString(), automaticPanel.required("siteId").asString())
            assertEquals(panelJudgeIds.toSet(), judgeIds.toSet())

            val disqualificationCompetition = UUID.randomUUID()
            val disqualificationSite = UUID.randomUUID()
            val disqualifiedEntry = UUID.randomUUID()
            insertCompetition(disqualificationCompetition.toString(), ownerId, "Disqualification", listOf(JudgingStage.CATEGORY_FINAL))
            jdbc.update("UPDATE competitions SET status = 'JUDGING' WHERE id = ?", disqualificationCompetition.toString())
            jdbc.update(
                "INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)",
                disqualificationSite.toString(),
                disqualificationCompetition.toString(),
                versionId,
                1,
                "Site",
            )
            jdbc.update(
                """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                VALUES (?, ?, ?, ?, ?, ?)""",
                disqualifiedEntry.toString(),
                disqualificationCompetition.toString(),
                brewerId,
                "Entry",
                styleId,
                versionId,
            )
            val disqualificationBase = "/api/v1/competitions/$disqualificationCompetition"
            val disqualificationPath = "$disqualificationBase/judging/entries/$disqualifiedEntry/disqualification"

            fun putDisqualification(
                session: MockHttpSession,
                comment: String,
            ) = mvc
                .perform(
                    put(disqualificationPath)
                        .session(session)
                        .header("X-CSRF-TOKEN", csrf(session))
                        .contentType("application/json")
                        .content("""{"comment":"$comment"}"""),
                ).andReturn()
                .response.status

            fun undoDisqualification(session: MockHttpSession) =
                mvc
                    .perform(
                        delete(disqualificationPath).session(session).header("X-CSRF-TOKEN", csrf(session)),
                    ).andReturn()
                    .response.status
            assertEquals(204, putDisqualification(other, "No"))
            assertEquals(403, putDisqualification(brewer, "No"))
            assertEquals(400, putDisqualification(owner, "  "))
            assertEquals(204, putDisqualification(owner, "  Mangler etikett  "))
            val ownEntries = mvc.perform(get("$disqualificationBase/entries").session(brewer)).andReturn().response
            assertEquals(
                "Mangler etikett",
                mapper
                    .readTree(ownEntries.contentAsByteArray)
                    .get(0)
                    .required("disqualificationComment")
                    .asString(),
            )
            val pagedEntries =
                mvc
                    .perform(get("$disqualificationBase/entries/page?page=0&size=1&sort=name&direction=desc&search=Entry").session(brewer))
                    .andReturn()
                    .response
            assertEquals(200, pagedEntries.status)
            assertEquals(1, mapper.readTree(pagedEntries.contentAsByteArray).required("totalItems").asInt())
            assertEquals(
                "Entry",
                mapper
                    .readTree(pagedEntries.contentAsByteArray)
                    .required("items")
                    .get(0)
                    .required("name")
                    .asString(),
            )
            val anotherEntries = mvc.perform(get("$disqualificationBase/entries").session(other)).andReturn().response
            assertEquals(0, mapper.readTree(anotherEntries.contentAsByteArray).size())
            val organizerView = mvc.perform(get("$disqualificationBase/judging").session(owner)).andReturn().response
            assertEquals(
                "Mangler etikett",
                mapper
                    .readTree(organizerView.contentAsByteArray)
                    .required("entries")
                    .get(0)
                    .required("disqualificationComment")
                    .asString(),
            )
            assertEquals(
                403,
                mvc
                    .perform(get("$disqualificationBase/judging").session(brewer))
                    .andReturn()
                    .response.status,
            )
            transaction.executeWithoutResult {
                assertEquals(
                    422,
                    assertThrows(ResponseStatusException::class.java) {
                        service.createRound(
                            disqualificationCompetition,
                            ownerUuid,
                            JudgingRoundWrite(disqualificationSite, JudgingStage.CATEGORY_FINAL, "Final", listOf(disqualifiedEntry)),
                        )
                    }.statusCode.value(),
                )
            }
            assertEquals(204, undoDisqualification(owner))
            val profile =
                """{"first_name":"Test","last_name":"User","address":"Gate 1","zip":"0001","city":"Oslo","phone":"+47 12345678","email":"brewer@example.test","brewery_name":"  Mitt bryggeri  "}"""
            assertEquals(
                204,
                mvc
                    .perform(
                        put("$auth/me")
                            .session(brewer)
                            .header("X-CSRF-TOKEN", csrf(brewer))
                            .contentType("application/json")
                            .content(profile),
                    ).andReturn()
                    .response.status,
            )
            val updatedProfile =
                mapper.readTree(
                    mvc
                        .perform(get("$auth/me").session(brewer))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals("Mitt bryggeri", updatedProfile.required("profile").required("brewery_name").asString())
            val resultsRound = UUID.randomUUID()
            jdbc.update(
                "INSERT INTO judging_rounds (id, site_id, stage, name, closed) VALUES (?, ?, ?, ?, TRUE)",
                resultsRound.toString(),
                disqualificationSite.toString(),
                "CATEGORY_FINAL",
                "Final",
            )
            jdbc.update(
                "INSERT INTO judging_round_entries (round_id, entry_id) VALUES (?, ?)",
                resultsRound.toString(),
                disqualifiedEntry.toString(),
            )
            val sheetAssignment = UUID.randomUUID()
            jdbc.update(
                "INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                sheetAssignment.toString(),
                disqualifiedEntry.toString(),
                otherId,
                resultsRound.toString(),
                45,
            )
            val criterion = JudgeCriterion(5.0, "Test comment")
            transaction.executeWithoutResult {
                val assignment = context.getBean(JudgingAssignmentRepository::class.java).findById(sheetAssignment).orElseThrow()
                assignment.sheet =
                    CompletedJudgeSheet(
                        JudgeSheet(
                            JudgeQualification.BJCP,
                            SampleContainer.CAN,
                            SampleFill.NORMAL,
                            null,
                            criterion,
                            criterion,
                            SampleColor.AMBER,
                            SampleClarity.CLEAR,
                            false,
                            criterion,
                            criterion,
                            SampleBody.MEDIUM,
                            SampleCarbonation.HIGH,
                        ),
                        LocalDate.of(2026, 11, 25),
                    )
            }

            fun pdfText(
                path: String,
                session: MockHttpSession,
                language: String,
                header: String,
            ): String {
                val response =
                    mvc
                        .perform(
                            get(path)
                                .session(session)
                                .param("lang", language)
                                .header("Accept-Language", header),
                        ).andReturn()
                        .response
                assertEquals(200, response.status)
                assertEquals("application/pdf", response.contentType)
                return Loader.loadPDF(response.contentAsByteArray).use { PDFTextStripper().getText(it) }
            }
            val roundPdf = "$disqualificationBase/results/rounds/$resultsRound/$disqualifiedEntry/judge-sheets.pdf"

            fun resultPayload(session: MockHttpSession) =
                mapper.readTree(
                    mvc
                        .perform(get("$disqualificationBase/results").session(session))
                        .andReturn()
                        .response.contentAsByteArray,
                )

            fun closedResults(session: MockHttpSession) = resultPayload(session).required("closedRounds")
            jdbc.update("UPDATE judging_rounds SET closed = FALSE WHERE id = ?", resultsRound.toString())
            assertEquals(0, closedResults(brewer).size())
            assertEquals(
                404,
                mvc
                    .perform(get(roundPdf).session(brewer))
                    .andReturn()
                    .response.status,
            )
            val openPreview =
                mapper.readTree(
                    mvc
                        .perform(get("$disqualificationBase/results/preview").session(owner))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            val openRound = openPreview.required("rounds").single { it.required("id").asString() == resultsRound.toString() }
            assertEquals(false, openRound.required("closed").asBoolean())
            assertEquals(
                1,
                openRound
                    .required("results")
                    .get(0)
                    .required("rank")
                    .asInt(),
            )
            assertEquals(
                45.0,
                openRound
                    .required("results")
                    .get(0)
                    .required("averageScore")
                    .asDouble(),
            )
            assertEquals(0, openPreview.required("results").size())
            val pendingAssignment = UUID.randomUUID()
            jdbc.update(
                "INSERT INTO judging_assignments (id, entry_id, judge_id, round_id) VALUES (?, ?, ?, ?)",
                pendingAssignment.toString(),
                disqualifiedEntry.toString(),
                ownerId,
                resultsRound.toString(),
            )
            val withPending =
                mapper.readTree(
                    mvc
                        .perform(get("$disqualificationBase/results/preview").session(owner))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(1, withPending.required("pendingReviews").asInt())
            jdbc.update("DELETE FROM judging_assignments WHERE id = ?", pendingAssignment.toString())
            jdbc.update("UPDATE judging_rounds SET closed = TRUE WHERE id = ?", resultsRound.toString())
            val closed = closedResults(brewer).get(0)
            assertEquals(
                1,
                closed
                    .required("results")
                    .get(0)
                    .required("rank")
                    .asInt(),
            )
            assertEquals(
                1,
                closed
                    .required("myResults")
                    .get(0)
                    .required("reviews")
                    .size(),
            )
            assertEquals(0, closedResults(other).size())
            assertEquals(
                404,
                mvc
                    .perform(get(roundPdf).session(other))
                    .andReturn()
                    .response.status,
            )
            assertEquals(true, pdfText(roundPdf, brewer, "en", "nb-NO").contains("Judging sheet"))
            assertEquals(
                204,
                mvc
                    .perform(
                        post("$disqualificationBase/results/publish")
                            .session(owner)
                            .header("X-CSRF-TOKEN", csrf(owner)),
                    ).andReturn()
                    .response.status,
            )
            val published = resultPayload(brewer)
            val pagedResults =
                mapper.readTree(
                    mvc
                        .perform(
                            get("$disqualificationBase/results/page")
                                .session(brewer)
                                .param("page", "0")
                                .param("size", "1")
                                .param("search", "Entry"),
                        ).andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(1, pagedResults.required("totalItems").asInt())
            assertEquals(
                disqualifiedEntry.toString(),
                pagedResults
                    .required("items")
                    .get(0)
                    .required("entryId")
                    .asString(),
            )
            val metadataOnly =
                mapper.readTree(
                    mvc
                        .perform(get("$disqualificationBase/results").session(brewer).param("includeResults", "false"))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(0, metadataOnly.required("results").size())
            assertEquals(1, metadataOnly.required("publishedRounds").size())
            assertEquals(
                0,
                metadataOnly
                    .required("publishedRounds")
                    .get(0)
                    .required("results")
                    .size(),
            )
            assertEquals(
                disqualifiedEntry.toString(),
                metadataOnly
                    .required("publishedRounds")
                    .get(0)
                    .required("myResults")
                    .get(0)
                    .required("result")
                    .required("entryId")
                    .asString(),
            )
            assertEquals(
                45.0,
                metadataOnly
                    .required("publishedRounds")
                    .get(0)
                    .required("myResults")
                    .get(0)
                    .required("result")
                    .required("averageScore")
                    .asDouble(),
            )
            val roundPage =
                mapper.readTree(
                    mvc
                        .perform(
                            get("$disqualificationBase/results/rounds/$resultsRound/page")
                                .session(brewer)
                                .param("page", "0")
                                .param("size", "1"),
                        ).andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(1, roundPage.required("totalItems").asInt())
            assertEquals(
                disqualifiedEntry.toString(),
                roundPage
                    .required("items")
                    .get(0)
                    .required("entryId")
                    .asString(),
            )
            assertEquals(
                1,
                roundPage
                    .required("items")
                    .get(0)
                    .required("rank")
                    .asInt(),
            )
            assertEquals(false, published.has("myResults"))
            assertEquals(false, published.has("categoryReviews"))
            assertEquals(listOf(disqualifiedEntry.toString()), published.required("ownEntryIds").toList().map { it.asString() })
            assertEquals(0, published.required("closedRounds").size())
            val publishedFlight = published.required("publishedRounds").get(0)
            assertEquals(resultsRound.toString(), publishedFlight.required("id").asString())
            assertEquals(
                1,
                publishedFlight
                    .required("results")
                    .get(0)
                    .required("rank")
                    .asInt(),
            )
            assertEquals(
                45.0,
                publishedFlight
                    .required("results")
                    .get(0)
                    .required("averageScore")
                    .asDouble(),
            )
            assertEquals(
                1,
                publishedFlight
                    .required("myResults")
                    .get(0)
                    .required("reviews")
                    .size(),
            )
            jdbc.update("UPDATE judging_assignments SET score = 42 WHERE id = ?", sheetAssignment.toString())
            assertEquals(publishedFlight, resultPayload(brewer).required("publishedRounds").get(0))
            jdbc.update("UPDATE judging_assignments SET score = 45 WHERE id = ?", sheetAssignment.toString())
            val ownPdf = "$disqualificationBase/results/$disqualifiedEntry/judge-sheets.pdf"
            val publishedRoundPdf = "$ownPdf?roundId=$resultsRound"
            assertEquals(true, pdfText(publishedRoundPdf, brewer, "en", "nb-NO").contains("Judging sheet"))
            assertEquals(
                404,
                mvc
                    .perform(get("$ownPdf?roundId=${UUID.randomUUID()}").session(brewer))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                404,
                mvc
                    .perform(get(publishedRoundPdf).session(other))
                    .andReturn()
                    .response.status,
            )
            val peerEntry = UUID.randomUUID().toString()
            jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'BREWER')", assignedId)
            jdbc.update(
                """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                VALUES (?, ?, ?, 'Peer entry', ?, ?)""",
                peerEntry,
                disqualificationCompetition.toString(),
                assignedId,
                styleId,
                versionId,
            )
            val qualifyingRound = UUID.randomUUID()
            jdbc.update(
                """
                INSERT INTO competition_result_reviews (
                    result_id, review_order, score, feedback, round_name, sheet, review_date,
                    round_id, round_stage, judge_name, judge_number
                )
                SELECT review.result_id, review.review_order + 1, 40, review.feedback, 'Qualification flight',
                    review.sheet, review.review_date, ?, 'PRELIMINARY', review.judge_name, review.judge_number
                FROM competition_result_reviews review
                JOIN competition_result_rows result ON result.id = review.result_id
                WHERE result.entry_id = ? AND review.round_id = ?
            """,
                qualifyingRound.toString(),
                disqualifiedEntry.toString(),
                resultsRound.toString(),
            )
            val qualifyingPdf = "$ownPdf?roundId=$qualifyingRound"

            fun publishedRounds(session: MockHttpSession) = resultPayload(session).required("publishedRounds").toList()

            fun ranks(rounds: List<JsonNode>) =
                rounds.associate { round ->
                    round.required("id").asString() to round.required("results").toList().map { it.required("rank").asInt() }
                }

            val expectedRanks = mapOf(qualifyingRound.toString() to listOf(1), resultsRound.toString() to listOf(1))
            for (sharing in listOf(false, true)) {
                jdbc.update(
                    "UPDATE competitions SET share_category_reviews = ? WHERE id = ?",
                    sharing,
                    disqualificationCompetition.toString(),
                )
                val ownRounds = publishedRounds(brewer)
                val peerRounds = publishedRounds(assigned)
                assertEquals(2, ownRounds.size)
                assertEquals(2, peerRounds.size)
                assertEquals(expectedRanks, ranks(ownRounds))
                assertEquals(expectedRanks, ranks(peerRounds))
                assertEquals(listOf(1, 1), ownRounds.map { it.required("myResults").size() })
                assertEquals(listOf(0, 0), peerRounds.map { it.required("myResults").size() })
                assertEquals(List(2) { if (sharing) 1 else 0 }, peerRounds.map { it.required("categoryReviews").size() })

                for ([path, roundName, otherRoundName] in listOf(
                    Triple(qualifyingPdf, "Qualification flight", "Final"),
                    Triple(publishedRoundPdf, "Final", "Qualification flight"),
                )) {
                    fun assertFlightPdf(session: MockHttpSession) {
                        val text = pdfText(path, session, "en", "nb-NO")
                        assertEquals(true, text.contains(roundName))
                        assertEquals(false, text.contains(otherRoundName))
                    }
                    assertFlightPdf(brewer)
                    if (sharing) {
                        assertFlightPdf(assigned)
                    } else {
                        assertEquals(
                            404,
                            mvc
                                .perform(get(path).session(assigned))
                                .andReturn()
                                .response.status,
                        )
                    }
                    assertEquals(
                        404,
                        mvc
                            .perform(get(path).session(other))
                            .andReturn()
                            .response.status,
                    )
                }
                assertEquals(0, closedResults(assigned).size())
                for (path in listOf(roundPdf, ownPdf)) {
                    if (sharing) {
                        assertEquals(true, pdfText(path, assigned, "en", "nb-NO").contains("Judging sheet"))
                    } else {
                        assertEquals(
                            404,
                            mvc
                                .perform(get(path).session(assigned))
                                .andReturn()
                                .response.status,
                        )
                    }
                }
            }
            jdbc.update("UPDATE competitions SET share_category_reviews = FALSE WHERE id = ?", disqualificationCompetition.toString())
            jdbc.update("DELETE FROM competition_result_reviews WHERE round_id = ?", qualifyingRound.toString())
            jdbc.update("DELETE FROM beer_entries WHERE id = ?", peerEntry)
            jdbc.update("DELETE FROM user_roles WHERE user_id = ? AND role = 'BREWER'", assignedId)
            val allPdf = "$disqualificationBase/results/judge-sheets.pdf"
            assertEquals(true, pdfText(ownPdf, brewer, "en", "nb-NO").contains("Judging sheet"))
            assertEquals(true, pdfText(allPdf, owner, "en", "nb-NO").contains("Judging sheet"))
            assertEquals(true, pdfText(ownPdf, brewer, "nb", "en-GB").contains("25.11.2026"))
            val defaultPdf = pdfText(ownPdf, brewer, "nb", "en-GB")
            val expectedJudge = jdbc.queryForObject("SELECT display_name FROM app_users WHERE id = ?", String::class.java, otherId)!!
            assertEquals(true, defaultPdf.contains("Anonymisert nr. 001"))
            assertEquals(false, defaultPdf.contains(expectedJudge))

            fun publishedJudgeLabel() =
                mapper
                    .readTree(
                        mvc
                            .perform(get("$disqualificationBase/results").session(brewer).header("Accept-Language", "nb-NO"))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).required("publishedRounds")
                    .get(0)
                    .required("myResults")
                    .get(0)
                    .required("reviews")
                    .get(0)
                    .required("judgeLabel")
                    .asString()
            assertEquals("Anonymisert nr. 001", publishedJudgeLabel())
            jdbc.update("UPDATE competitions SET show_judge_names = TRUE WHERE id = ?", disqualificationCompetition.toString())
            assertEquals(expectedJudge, publishedJudgeLabel())
            assertEquals(true, pdfText(ownPdf, brewer, "en", "nb-NO").contains(expectedJudge))
            assertEquals(true, pdfText(roundPdf, brewer, "nb", "en-GB").contains(expectedJudge))
            jdbc.update("UPDATE competitions SET show_judge_names = FALSE WHERE id = ?", disqualificationCompetition.toString())
            assertEquals("Anonymisert nr. 001", publishedJudgeLabel())

            val headerPdf = mvc.perform(get(ownPdf).session(brewer).header("Accept-Language", "en-GB")).andReturn().response
            assertEquals(200, headerPdf.status)
            assertEquals(true, Loader.loadPDF(headerPdf.contentAsByteArray).use { PDFTextStripper().getText(it) }.contains("Judging sheet"))
            assertEquals(
                403,
                mvc
                    .perform(get(allPdf).session(brewer).param("lang", "en"))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                400,
                mvc
                    .perform(get(ownPdf).session(brewer).param("lang", "fr"))
                    .andReturn()
                    .response.status,
            )

            fun publishedResults() =
                mapper
                    .readTree(
                        mvc
                            .perform(get("$disqualificationBase/results").session(brewer))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).required("results")
            assertEquals("Mitt bryggeri", publishedResults().get(0).required("breweryName").asString())
            val withoutBrewery = profile.replace("  Mitt bryggeri  ", "  ")
            assertEquals(
                204,
                mvc
                    .perform(
                        put("$auth/me")
                            .session(brewer)
                            .header("X-CSRF-TOKEN", csrf(brewer))
                            .contentType("application/json")
                            .content(withoutBrewery),
                    ).andReturn()
                    .response.status,
            )
            assertEquals("Mitt bryggeri", publishedResults().get(0).required("breweryName").asString())
            val preview =
                mapper.readTree(
                    mvc
                        .perform(get("$disqualificationBase/results/preview").session(owner))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(
                "Test User",
                preview
                    .required("results")
                    .get(0)
                    .required("breweryName")
                    .asString(),
            )
            assertEquals(204, putDisqualification(owner, "Ikke tillatt"))
            assertEquals(0, publishedResults().size())
            assertEquals(204, undoDisqualification(owner))
            assertEquals("Mitt bryggeri", publishedResults().get(0).required("breweryName").asString())
            val withdrawnEntry = UUID.randomUUID()
            jdbc.update(
                """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                VALUES (?, ?, ?, ?, ?, ?)""",
                withdrawnEntry.toString(),
                disqualificationCompetition.toString(),
                brewerId,
                "Withdrawn",
                styleId,
                versionId,
            )
            jdbc.update(
                "INSERT INTO judging_round_entries (round_id, entry_id) VALUES (?, ?)",
                resultsRound.toString(),
                withdrawnEntry.toString(),
            )
            jdbc.update(
                "INSERT INTO judging_assignments (id, entry_id, judge_id, round_id, score) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID().toString(),
                withdrawnEntry.toString(),
                otherId,
                resultsRound.toString(),
                44,
            )
            assertEquals(
                204,
                mvc
                    .perform(
                        post("$disqualificationBase/results/publish")
                            .session(owner)
                            .header("X-CSRF-TOKEN", csrf(owner)),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                204,
                mvc
                    .perform(
                        put("$disqualificationBase/judging/entries/$withdrawnEntry/disqualification")
                            .session(owner)
                            .header("X-CSRF-TOKEN", csrf(owner))
                            .contentType("application/json")
                            .content("""{"comment":"Withdrawn"}"""),
                    ).andReturn()
                    .response.status,
            )
            jdbc.update("DELETE FROM judging_assignments WHERE entry_id = ?", withdrawnEntry.toString())
            jdbc.update("DELETE FROM beer_entries WHERE id = ?", withdrawnEntry.toString())
            assertEquals(1, publishedResults().size())
            assertEquals(disqualifiedEntry.toString(), publishedResults().get(0).required("entryId").asString())
            val excluded = UUID.randomUUID()
            jdbc.update(
                """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                VALUES (?, ?, ?, ?, ?, ?)""",
                excluded.toString(),
                disqualificationCompetition.toString(),
                brewerId,
                "Excluded",
                styleId,
                versionId,
            )
            assertEquals(
                204,
                mvc
                    .perform(
                        put("$disqualificationBase/judging/entries/$excluded/disqualification")
                            .session(owner)
                            .header("X-CSRF-TOKEN", csrf(owner))
                            .contentType("application/json")
                            .content("""{"comment":"Not eligible"}"""),
                    ).andReturn()
                    .response.status,
            )
            val filteredPreview =
                mapper.readTree(
                    mvc
                        .perform(get("$disqualificationBase/results/preview").session(owner))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(0, filteredPreview.required("unscoredEntries").asInt())
            jdbc.update("DELETE FROM judging_assignments WHERE round_id = ?", resultsRound.toString())
            jdbc.update("DELETE FROM judging_round_entries WHERE round_id = ?", resultsRound.toString())
            jdbc.update("DELETE FROM judging_rounds WHERE id = ?", resultsRound.toString())
            val created =
                transaction.execute {
                    service.createRound(
                        disqualificationCompetition,
                        ownerUuid,
                        JudgingRoundWrite(disqualificationSite, JudgingStage.CATEGORY_FINAL, "Final", listOf(disqualifiedEntry)),
                    )
                }
            assertEquals(409, putDisqualification(owner, "For sent"))
            transaction.executeWithoutResult { roundDeletion.deleteRound(disqualificationCompetition, ownerUuid, created.id) }
            assertEquals(409, putDisqualification(owner, "Fortsatt for sent"))
            assertEquals(409, undoDisqualification(owner))

            val judgeDisqualificationCompetition = UUID.randomUUID()
            val judgeDisqualificationSite = UUID.randomUUID()
            val judgeDisqualificationEntry = UUID.randomUUID()
            val judgeDisqualificationAssignment = UUID.randomUUID()
            insertCompetition(judgeDisqualificationCompetition.toString(), ownerId, "Judge disqualification")
            jdbc.update("UPDATE competitions SET status = 'JUDGING' WHERE id = ?", judgeDisqualificationCompetition.toString())
            jdbc.update(
                "INSERT INTO judging_sites VALUES (?, ?, ?, ?, ?)",
                judgeDisqualificationSite.toString(),
                judgeDisqualificationCompetition.toString(),
                versionId,
                1,
                "Site",
            )
            jdbc.update("INSERT INTO judging_site_judges VALUES (?, ?)", judgeDisqualificationSite.toString(), otherId)
            jdbc.update(
                """INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id)
                VALUES (?, ?, ?, ?, ?, ?)""",
                judgeDisqualificationEntry.toString(),
                judgeDisqualificationCompetition.toString(),
                brewerId,
                "Entry",
                styleId,
                versionId,
            )
            val judgeRound =
                transaction.execute {
                    service.createRound(
                        judgeDisqualificationCompetition,
                        ownerUuid,
                        JudgingRoundWrite(
                            judgeDisqualificationSite,
                            JudgingStage.PRELIMINARY,
                            "Preliminary",
                            listOf(judgeDisqualificationEntry),
                        ),
                    )
                }
            jdbc.update(
                "INSERT INTO judging_assignments (id, entry_id, judge_id, round_id) VALUES (?, ?, ?, ?)",
                judgeDisqualificationAssignment.toString(),
                judgeDisqualificationEntry.toString(),
                otherId,
                judgeRound.id.toString(),
            )
            val judgeDisqualificationBase = "/api/v1/competitions/$judgeDisqualificationCompetition"
            val judgeDisqualificationPath =
                "$judgeDisqualificationBase/judge-assignments/$judgeDisqualificationAssignment/disqualification"

            fun judgeDisqualify(
                session: MockHttpSession,
                comment: String,
            ) = mvc
                .perform(
                    put(judgeDisqualificationPath)
                        .session(session)
                        .header("X-CSRF-TOKEN", csrf(session))
                        .contentType("application/json")
                        .content("""{"comment":"$comment"}"""),
                ).andReturn()
                .response.status
            assertEquals(403, judgeDisqualify(owner, "Organizer cannot use judge endpoint"))
            assertEquals(400, judgeDisqualify(other, "  "))
            assertEquals(
                1,
                mapper
                    .readTree(
                        mvc
                            .perform(get("$judgeDisqualificationBase/judge-assignments").session(other))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).size(),
            )
            val pagedJudgeAssignments =
                mvc
                    .perform(
                        get("$judgeDisqualificationBase/judge-assignments/page?page=0&size=1&sort=name&direction=asc&search=Entry")
                            .session(other),
                    ).andReturn()
                    .response
            assertEquals(200, pagedJudgeAssignments.status)
            assertEquals(1, mapper.readTree(pagedJudgeAssignments.contentAsByteArray).required("totalItems").asInt())
            assertEquals(
                judgeRound.id.toString(),
                mapper
                    .readTree(pagedJudgeAssignments.contentAsByteArray)
                    .required("items")
                    .get(0)
                    .required("round")
                    .required("id")
                    .asString(),
            )
            assertEquals(204, judgeDisqualify(other, "  Damaged seal  "))
            val emptyJudgePage =
                mapper.readTree(
                    mvc
                        .perform(get("$judgeDisqualificationBase/judge-assignments/page?page=0&size=1").session(other))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(0, emptyJudgePage.required("totalItems").asInt())
            assertEquals(0, emptyJudgePage.required("items").size())
            val judgeAssignments =
                mvc
                    .perform(get("$judgeDisqualificationBase/judge-assignments").session(other))
                    .andReturn()
                    .response
            assertEquals(0, mapper.readTree(judgeAssignments.contentAsByteArray).size())
            assertEquals(
                400,
                mvc
                    .perform(
                        put("$judgeDisqualificationBase/judge-assignments/$judgeDisqualificationAssignment")
                            .session(other)
                            .header("X-CSRF-TOKEN", csrf(other))
                            .contentType("application/json")
                            .content("""{"score":"NaN"}"""),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                409,
                mvc
                    .perform(
                        put("$judgeDisqualificationBase/judge-assignments/$judgeDisqualificationAssignment")
                            .session(other)
                            .header("X-CSRF-TOKEN", csrf(other))
                            .contentType("application/json")
                            .content("{}"),
                    ).andReturn()
                    .response.status,
            )
            transaction.executeWithoutResult { roundClosing.closeRound(judgeDisqualificationCompetition, ownerUuid, judgeRound.id) }
            assertEquals(409, judgeDisqualify(other, "After close"))

            val tiedEntryId = UUID.fromString("00000000-0000-0000-0000-000000000001")
            jdbc.update(
                "INSERT INTO beer_entries (id, competition_id, brewer_id, name, style_id, style_version_id) VALUES (?, ?, ?, 'Entry', ?, ?)",
                tiedEntryId.toString(),
                disqualificationCompetition.toString(),
                brewerId,
                styleId,
                versionId,
            )
            val firstEntryPage =
                mapper.readTree(
                    mvc
                        .perform(get("$disqualificationBase/entries/page?page=0&size=1&search=Entry").session(brewer))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            val secondEntryPage =
                mapper.readTree(
                    mvc
                        .perform(get("$disqualificationBase/entries/page?page=1&size=1&search=Entry").session(brewer))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(2, firstEntryPage.required("totalItems").asInt())
            assertEquals(
                tiedEntryId.toString(),
                firstEntryPage
                    .required("items")
                    .get(0)
                    .required("id")
                    .asString(),
            )
            assertEquals(
                disqualifiedEntry.toString(),
                secondEntryPage
                    .required("items")
                    .get(0)
                    .required("id")
                    .asString(),
            )
        }
    }
}
