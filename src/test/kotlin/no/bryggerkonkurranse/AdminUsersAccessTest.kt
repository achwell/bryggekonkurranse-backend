package no.bryggerkonkurranse

import io.micrometer.core.instrument.MeterRegistry
import jakarta.servlet.Filter
import no.bryggerkonkurranse.configuration.SessionUser
import no.bryggerkonkurranse.util.credentialDigest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpSession
import org.springframework.security.core.context.SecurityContext
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.ObjectMapper
import java.util.UUID

class AdminUsersAccessTest {
    @Test
    fun `user management requires a current admin account`() {
        startTestApplication("admin-users").use { context ->
            val mvc =
                MockMvcBuilders
                    .webAppContextSetup(context as WebApplicationContext)
                    .addFilter<DefaultMockMvcBuilder>(
                        context.getBean("springSecurityFilterChain", Filter::class.java),
                        "/*",
                    ).build()
            val jdbc = context.getBean(JdbcTemplate::class.java)
            jdbc.execute("CREATE TABLE registration_state (id CHAR(36) PRIMARY KEY, first_user_created BOOLEAN NOT NULL)")
            jdbc.execute("CREATE TABLE profile_pictures (user_id CHAR(36) PRIMARY KEY, revision CHAR(36), content BLOB)")
            jdbc.execute("CREATE TABLE style_guideline_settings (id CHAR(36) PRIMARY KEY, default_guideline_id CHAR(36))")
            jdbc.update("INSERT INTO style_guideline_settings (id) VALUES ('00000000-0000-0000-0000-000000000001')")
            jdbc.update("INSERT INTO registration_state VALUES ('00000000-0000-0000-0000-000000000001', FALSE)")
            val mapper = context.getBean(ObjectMapper::class.java)
            for ([language, expected] in listOf(
                "en" to "Sign in",
                "en-GB" to "Sign in",
                "EN_us" to "Sign in",
                "nb" to "Logg inn",
                "nb-NO" to "Logg inn",
                "no" to "Logg inn",
                "nn-NO" to "Logg inn",
                "fr" to "Logg inn",
                "enough" to "Logg inn",
                "en--GB" to "Logg inn",
            )) {
                val response = mvc.perform(get("/api/v1/messages/$language")).andReturn().response
                assertEquals(200, response.status)
                val catalog = mapper.readTree(response.contentAsByteArray)
                assertEquals(expected, catalog.required("common").required("signIn").asString())
                assertTrue(catalog.required("backend").required("pdf").isObject)
            }
            assertEquals(
                400,
                mvc
                    .perform(get("/api/v2/messages/en"))
                    .andReturn()
                    .response.status,
            )
            val auth = "/api/v1/auth"
            val users = "/api/v1/admin/users"
            val organizationsApi = "/api/v1/admin/organizations"

            fun profile(email: String) =
                """
                {"first_name":"Ola","last_name":"Nordmann","address":"Gate 1","zip":"0001",
                 "city":"Oslo","phone":"+47 12345678","email":"$email"}
                """.trimIndent()

            fun csrf(session: MockHttpSession): String {
                val response = mvc.perform(get("$auth/csrf").session(session)).andReturn().response
                assertEquals(200, response.status)
                return mapper.readTree(response.contentAsByteArray).required("token").asString()
            }

            fun registration(email: String) = """{"password":"test-password","profile":${profile(email)}}"""

            fun login(email: String): MockHttpSession {
                val session = MockHttpSession()
                val result =
                    mvc
                        .perform(
                            post("$auth/login")
                                .session(session)
                                .header("X-CSRF-TOKEN", csrf(session))
                                .param("email", email)
                                .param("password", "test-password"),
                        ).andReturn()
                assertEquals(204, result.response.status)
                return result.request.session as MockHttpSession
            }

            assertEquals(
                401,
                mvc
                    .perform(get(users))
                    .andReturn()
                    .response.status,
            )
            val guest = MockHttpSession()
            for (phone in listOf("1234567", "1234567890", "1234abcd", "+1234567")) {
                val invalid = registration("invalid@example.test").replace("+47 12345678", phone)
                assertEquals(
                    400,
                    mvc
                        .perform(
                            post("$auth/register")
                                .session(guest)
                                .header("X-CSRF-TOKEN", csrf(guest))
                                .contentType("application/json")
                                .content(invalid),
                        ).andReturn()
                        .response.status,
                )
            }
            assertEquals(
                201,
                mvc
                    .perform(
                        post("$auth/register")
                            .session(guest)
                            .header("X-CSRF-TOKEN", csrf(guest))
                            .contentType("application/json")
                            .content(
                                registration("Admin-Test@example.test").replace("+47 12345678", "+47 999 99 999"),
                            ),
                    ).andReturn()
                    .response.status,
            )
            val admin = login("admin-test@example.test")
            val regularUser = MockHttpSession()
            assertEquals(
                201,
                mvc
                    .perform(
                        post("$auth/register")
                            .session(regularUser)
                            .header("X-CSRF-TOKEN", csrf(regularUser))
                            .contentType("application/json")
                            .content(registration("regular-style-user@example.test")),
                    ).andReturn()
                    .response.status,
            )
            jdbc.update(
                "UPDATE local_accounts SET password_hash = ? WHERE user_id = (SELECT id FROM app_users WHERE email = ?)",
                Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode("test-password"),
                "regular-style-user@example.test",
            )
            val regularSession = login("regular-style-user@example.test")
            assertEquals(
                1.0,
                context
                    .getBean(MeterRegistry::class.java)
                    .get("app.security.password_hash.upgrades")
                    .tag("to", "pbkdf2_v5_8")
                    .counter()
                    .count(),
            )
            assertTrue(
                jdbc.queryForObject(
                    "SELECT password_hash LIKE '{pbkdf2@SpringSecurity_v5_8}%' FROM local_accounts WHERE user_id = (SELECT id FROM app_users WHERE email = ?)",
                    Boolean::class.java,
                    "regular-style-user@example.test",
                ) ?: false,
            )
            val guidelines = "/api/v1/style-guidelines"
            val rawMigratedHash =
                jdbc.queryForObject(
                    "SELECT password_hash FROM local_accounts WHERE user_id = (SELECT id FROM app_users WHERE email = ?)",
                    String::class.java,
                    "regular-style-user@example.test",
                )
            val migratedHash = checkNotNull(rawMigratedHash)
            val sessionPrincipal =
                checkNotNull((regularSession.getAttribute("SPRING_SECURITY_CONTEXT") as SecurityContext).authentication)
                    .principal as SessionUser
            assertEquals(credentialDigest(migratedHash), sessionPrincipal.credentialStamp)
            assertEquals(
                200,
                mvc
                    .perform(get(guidelines).session(regularSession))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                403,
                mvc
                    .perform(get("/unknown-route").session(regularSession))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                403,
                mvc
                    .perform(get("/api/v1/unknown").session(regularSession))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                401,
                mvc
                    .perform(get("$auth/register"))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                200,
                mvc
                    .perform(head(guidelines).session(regularSession))
                    .andReturn()
                    .response.status,
            )
            val deniedWriteRequests =
                listOf(
                    post(guidelines).contentType("application/json").content("{\"name\":\"Test\"}"),
                    put("$guidelines/${UUID.randomUUID()}").contentType("application/json").content("{\"name\":\"Test\"}"),
                    delete("$guidelines/${UUID.randomUUID()}"),
                )
            for (request in deniedWriteRequests) {
                assertEquals(
                    403,
                    mvc
                        .perform(request.session(regularSession).header("X-CSRF-TOKEN", csrf(regularSession)))
                        .andReturn()
                        .response.status,
                )
            }
            val createdGuideline =
                mvc
                    .perform(
                        post(guidelines)
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content("{\"name\":\"Admin test guideline\"}"),
                    ).andReturn()
                    .response
            assertEquals(201, createdGuideline.status)
            val guidelineId = mapper.readTree(createdGuideline.contentAsByteArray).required("id").asString()
            assertEquals(
                200,
                mvc
                    .perform(
                        put("$guidelines/$guidelineId")
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content("{\"name\":\"Updated admin guideline\"}"),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                204,
                mvc
                    .perform(delete("$guidelines/$guidelineId").session(admin).header("X-CSRF-TOKEN", csrf(admin)))
                    .andReturn()
                    .response.status,
            )
            val userPage =
                mvc
                    .perform(
                        get("$users/page")
                            .session(admin)
                            .param("page", "0")
                            .param("size", "1")
                            .param("search", "Nordmann"),
                    ).andReturn()
                    .response
            assertEquals(200, userPage.status)
            val pagedUsers = mapper.readTree(userPage.contentAsByteArray)
            assertEquals(2, pagedUsers.required("totalItems").asInt())
            assertEquals(1, pagedUsers.required("items").size())
            val adminId = jdbc.queryForObject("SELECT id FROM app_users WHERE email = ?", String::class.java, "admin-test@example.test")!!
            val organizationId = UUID.randomUUID().toString()
            jdbc
                .update(
                    "INSERT INTO organizations (id, name, organization_number, locked) VALUES (?, 'Test organization', '111111111', FALSE)",
                    organizationId,
                )
            jdbc
                .update(
                    "INSERT INTO organization_memberships (id, organization_id, user_id, role) VALUES (?, ?, ?, 'ADMIN')",
                    UUID.randomUUID().toString(),
                    organizationId,
                    adminId,
                )
            val demoOrganizationId = "00000000-0000-0000-0000-000000000001"
            jdbc
                .update(
                    "INSERT INTO organizations (id, name, organization_number, locked) VALUES (?, 'Demo-organisasjon', '000000000', FALSE)",
                    demoOrganizationId,
                )
            val createdOrganization =
                mvc
                    .perform(
                        post(organizationsApi)
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content(
                                """{"name":"Created organization","organizationNumber":"123456789","logoDataUrl":"data:image/png;base64,aGVsbG8="}""",
                            ),
                    ).andReturn()
                    .response
            assertEquals(201, createdOrganization.status)
            val createdOrganizationId = mapper.readTree(createdOrganization.contentAsByteArray).required("id").asString()
            assertEquals("123456789", mapper.readTree(createdOrganization.contentAsByteArray).required("organizationNumber").asString())
            assertEquals(
                "data:image/png;base64,aGVsbG8=",
                mapper.readTree(createdOrganization.contentAsByteArray).required("logoDataUrl").asString(),
            )
            for (invalidNumber in listOf("12345678", "1234567890", "12345abcd")) {
                assertEquals(
                    400,
                    mvc
                        .perform(
                            post(organizationsApi)
                                .session(admin)
                                .header("X-CSRF-TOKEN", csrf(admin))
                                .contentType("application/json")
                                .content("""{"name":"Invalid org $invalidNumber","organizationNumber":"$invalidNumber"}"""),
                        ).andReturn()
                        .response.status,
                )
            }
            assertEquals(
                400,
                mvc
                    .perform(
                        post(organizationsApi)
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content(
                                """{"name":"Invalid logo","organizationNumber":"123456780","logoDataUrl":"data:image/gif;base64,aGVsbG8="}""",
                            ),
                    ).andReturn()
                    .response.status,
            )
            val me = mvc.perform(get("$auth/me").session(admin)).andReturn().response
            assertEquals(200, me.status)
            val selectableOrganizations = mapper.readTree(me.contentAsByteArray).required("organizations")
            assertFalse(
                (0 until selectableOrganizations.size()).any {
                    selectableOrganizations.get(it).required("id").asString() == demoOrganizationId
                },
            )
            val organizationRegistration =
                """{"account":${registration("org-admin@example.test")},"organization":{"name":"Login-created organization","organizationNumber":"765432109"}}"""
            assertEquals(
                400,
                mvc
                    .perform(
                        post("$auth/register-organization")
                            .session(guest)
                            .header("X-CSRF-TOKEN", csrf(guest))
                            .contentType("application/json")
                            .content(organizationRegistration.replace("765432109", "76543210")),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                201,
                mvc
                    .perform(
                        post("$auth/register-organization")
                            .session(guest)
                            .header("X-CSRF-TOKEN", csrf(guest))
                            .contentType("application/json")
                            .content(organizationRegistration),
                    ).andReturn()
                    .response.status,
            )
            val organizationAdminId =
                jdbc
                    .queryForObject("SELECT id FROM app_users WHERE email = ?", String::class.java, "org-admin@example.test")!!
            assertEquals(
                1,
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM organizations o JOIN organization_memberships m ON m.organization_id = o.id WHERE o.organization_number = '765432109' AND m.user_id = ? AND m.role = 'ADMIN'",
                    Int::class.java,
                    organizationAdminId,
                ),
            )
            assertEquals(
                1,
                jdbc
                    .queryForObject(
                        "SELECT COUNT(*) FROM user_roles WHERE user_id = ? AND role = 'BREWER'",
                        Int::class.java,
                        organizationAdminId,
                    ),
            )
            val organizationAdmin = login("org-admin@example.test")
            val organizationAdminUsers = mvc.perform(get(users).session(organizationAdmin)).andReturn().response
            assertEquals(200, organizationAdminUsers.status)
            val organizationAdminListed = mapper.readTree(organizationAdminUsers.contentAsByteArray).toList()
            assertEquals(
                listOf("org-admin@example.test"),
                organizationAdminListed.map { it.required("profile").required("email").asString() },
            )
            val organizationAdminOrganizationId =
                jdbc.queryForObject(
                    "SELECT id FROM organizations WHERE organization_number = '765432109'",
                    String::class.java,
                )!!
            assertEquals(
                403,
                mvc
                    .perform(
                        post(users)
                            .session(organizationAdmin)
                            .header("X-CSRF-TOKEN", csrf(organizationAdmin))
                            .param("organizationId", organizationId)
                            .contentType("application/json")
                            .content(registration("outside-org@example.test")),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                201,
                mvc
                    .perform(
                        post(users)
                            .session(organizationAdmin)
                            .header("X-CSRF-TOKEN", csrf(organizationAdmin))
                            .param("organizationId", organizationAdminOrganizationId)
                            .contentType("application/json")
                            .content(registration("inside-org@example.test")),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                1,
                jdbc.queryForObject(
                    "SELECT COUNT(*) FROM app_users u JOIN organization_memberships m ON m.user_id = u.id WHERE u.email = 'inside-org@example.test' AND m.organization_id = ?",
                    Int::class.java,
                    organizationAdminOrganizationId,
                ),
            )
            assertEquals(
                403,
                mvc
                    .perform(
                        post(guidelines)
                            .session(organizationAdmin)
                            .header("X-CSRF-TOKEN", csrf(organizationAdmin))
                            .contentType("application/json")
                            .content("{\"name\":\"Organization admin guideline\"}"),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                200,
                mvc
                    .perform(
                        put("$organizationsApi/$createdOrganizationId")
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content("""{"name":"Renamed organization","organizationNumber":"987654321"}"""),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                204,
                mvc
                    .perform(
                        delete("$organizationsApi/$createdOrganizationId").session(admin).header("X-CSRF-TOKEN", csrf(admin)),
                    ).andReturn()
                    .response.status,
            )
            val internationalProfile = profile("admin-test@example.test").replace("+47 12345678", "+1 2125551234")
            assertEquals(
                204,
                mvc
                    .perform(
                        put("$auth/me")
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content(internationalProfile),
                    ).andReturn()
                    .response.status,
            )
            val invalidProfile = profile("admin-test@example.test").replace("+47 12345678", "1234567")
            assertEquals(
                400,
                mvc
                    .perform(
                        put("$auth/me")
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content(invalidProfile),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                400,
                mvc
                    .perform(
                        post(users)
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content(registration("invalid-admin@example.test").replace("+47 12345678", "1234567")),
                    ).andReturn()
                    .response.status,
            )
            val creation = registration("admin-created-brewer@example.test")
            assertEquals(
                403,
                mvc
                    .perform(post(users).session(admin).contentType("application/json").content(creation))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                201,
                mvc
                    .perform(
                        post(users)
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content(creation),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                409,
                mvc
                    .perform(
                        post("$auth/register")
                            .session(guest)
                            .header("X-CSRF-TOKEN", csrf(guest))
                            .contentType("application/json")
                            .content(
                                registration("admin-test@example.test"),
                            ),
                    ).andReturn()
                    .response.status,
            )
            val brewer = login("Admin-Created-Brewer@Example.test")
            assertEquals(
                403,
                mvc
                    .perform(get(organizationsApi).session(brewer))
                    .andReturn()
                    .response.status,
            )
            val listing = mvc.perform(get(users).session(admin)).andReturn().response
            assertEquals(200, listing.status)
            assertFalse(listing.contentAsString.contains("password", ignoreCase = true))
            assertFalse(listing.contentAsString.contains("username", ignoreCase = true))
            val listed = mapper.readTree(listing.contentAsByteArray).toList()
            val first = listed.single { it.required("profile").required("email").asString() == "admin-test@example.test" }
            assertEquals(listOf("BREWER", "MASTER"), first.required("roles").toList().map { it.asString() })
            assertTrue(
                first.required("organizations").toList().any { it.required("roles").toList().any { role -> role.asString() == "ADMIN" } },
            )
            val second = listed.single { it.required("profile").required("email").asString() == "admin-created-brewer@example.test" }
            assertEquals(listOf("BREWER"), second.required("roles").toList().map { it.asString() })
            val id = UUID.fromString(second.required("id").asString())
            jdbc
                .update(
                    "INSERT INTO organization_memberships (id, organization_id, user_id, role) VALUES (?, ?, ?, 'JUDGE')",
                    UUID.randomUUID().toString(),
                    organizationId,
                    id.toString(),
                )
            assertEquals(
                403,
                mvc
                    .perform(
                        put("$users/$id")
                            .session(organizationAdmin)
                            .header("X-CSRF-TOKEN", csrf(organizationAdmin))
                            .contentType("application/json")
                            .content("""{"profile":${profile("admin-created-brewer@example.test")},"roles":["BREWER"]}"""),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                403,
                mvc
                    .perform(get(users).session(brewer))
                    .andReturn()
                    .response.status,
            )

            fun setQualifications(
                session: MockHttpSession,
                qualifications: String,
            ) = mvc
                .perform(
                    put("$users/$id")
                        .session(session)
                        .header("X-CSRF-TOKEN", csrf(session))
                        .contentType("application/json")
                        .content(
                            """{"profile":${profile(
                                "admin-created-brewer@example.test",
                            )},"roles":["BREWER"],"judgeQualifications":$qualifications}""",
                        ),
                ).andReturn()
                .response.status
            assertEquals(403, setQualifications(brewer, """["NORBRYGG"]"""))
            assertEquals(400, setQualifications(admin, """["NORBRYGG","NOT_CERTIFIED"]"""))
            assertEquals(204, setQualifications(admin, """["NORBRYGG","BJCP"]"""))

            fun setJudgeActive(active: Boolean) =
                mvc
                    .perform(
                        put("$users/$id/judge-active")
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content("""{"active":$active}"""),
                    ).andReturn()
                    .response.status
            assertEquals(204, setJudgeActive(false))
            val inactiveJudge =
                mapper
                    .readTree(
                        mvc
                            .perform(get(users).session(admin))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).single { it.required("id").asString() == id.toString() }
            assertEquals(false, inactiveJudge.required("judgeActive").asBoolean())
            assertEquals(
                200,
                mvc
                    .perform(get("$auth/me").session(brewer))
                    .andReturn()
                    .response.status,
            )
            assertEquals(204, setJudgeActive(true))
            val judge =
                mapper
                    .readTree(
                        mvc
                            .perform(get(users).session(admin))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).single { it.required("id").asString() == id.toString() }
            assertEquals(
                setOf("NORBRYGG", "BJCP"),
                judge
                    .required("judgeQualifications")
                    .toList()
                    .map { it.asString() }
                    .toSet(),
            )
            assertEquals(true, judge.required("judgeActive").asBoolean())
            val judgeProfile =
                mapper.readTree(
                    mvc
                        .perform(get("/api/v1/auth/me").session(brewer))
                        .andReturn()
                        .response.contentAsByteArray,
                )
            assertEquals(
                setOf("NORBRYGG", "BJCP"),
                judgeProfile
                    .required("judgeQualifications")
                    .toList()
                    .map { it.asString() }
                    .toSet(),
            )
            assertEquals(
                400,
                mvc
                    .perform(
                        put("$users/$id")
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content(
                                """{"profile":${profile(
                                    "admin-created-brewer@example.test",
                                ).replace("+47 12345678", "1234567")},"roles":["BREWER"]}""",
                            ),
                    ).andReturn()
                    .response.status,
            )

            assertEquals(
                400,
                mvc
                    .perform(
                        put("$users/$id")
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType(
                                "application/json",
                            ).content("""{"profile":${profile("admin-created-brewer@example.test")},"roles":["ADMIN","BREWER"]}"""),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                403,
                mvc
                    .perform(get(users).session(brewer))
                    .andReturn()
                    .response.status,
            )

            assertEquals(
                204,
                mvc
                    .perform(
                        put("$users/$id")
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType(
                                "application/json",
                            ).content("""{"profile":${profile("admin-created-brewer@example.test")},"roles":["BREWER"]}"""),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                403,
                mvc
                    .perform(get(users).session(brewer))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                204,
                mvc
                    .perform(delete("$users/$id").session(admin).header("X-CSRF-TOKEN", csrf(admin)))
                    .andReturn()
                    .response.status,
            )
            assertEquals(
                201,
                mvc
                    .perform(
                        post(users)
                            .session(admin)
                            .header("X-CSRF-TOKEN", csrf(admin))
                            .contentType("application/json")
                            .content(creation),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(
                401,
                mvc
                    .perform(get(users).session(brewer))
                    .andReturn()
                    .response.status,
            )
        }
    }
}
