package no.bryggerkonkurranse

import jakarta.servlet.Filter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
            jdbc.update("INSERT INTO registration_state VALUES ('00000000-0000-0000-0000-000000000001', FALSE)")
            val mapper = context.getBean(ObjectMapper::class.java)
            for ((language, expected) in listOf(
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
            val listing = mvc.perform(get(users).session(admin)).andReturn().response
            assertEquals(200, listing.status)
            assertFalse(listing.contentAsString.contains("password", ignoreCase = true))
            assertFalse(listing.contentAsString.contains("username", ignoreCase = true))
            val listed = mapper.readTree(listing.contentAsByteArray).toList()
            val first = listed.single { it.required("profile").required("email").asString() == "admin-test@example.test" }
            assertEquals(listOf("ADMIN"), first.required("roles").toList().map { it.asString() })
            val second = listed.single { it.required("profile").required("email").asString() == "admin-created-brewer@example.test" }
            assertEquals(listOf("BREWER"), second.required("roles").toList().map { it.asString() })
            val id = UUID.fromString(second.required("id").asString())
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
                            )},"roles":["BREWER","JUDGE"],"judgeQualifications":$qualifications}""",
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
                204,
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
                200,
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
