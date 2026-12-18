package no.bryggerkonkurranse

import jakarta.servlet.Filter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpSession
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.ObjectMapper
import java.security.MessageDigest
import java.util.Base64
import java.util.HexFormat

class AccountLockingPasswordResetTest {
    @Test
    fun `locked users and organizations cannot sign in and reset password works`() {
        startTestApplication(
            "account-lock-password-reset",
            "create-drop",
            "--app.password-reset.from=noreply@example.test",
            "--spring.mail.host=127.0.0.1",
            "--spring.mail.port=1",
        ).use { context ->
            val mvc =
                MockMvcBuilders
                    .webAppContextSetup(context as WebApplicationContext)
                    .addFilter<DefaultMockMvcBuilder>(context.getBean("springSecurityFilterChain", Filter::class.java), "/*")
                    .build()
            val jdbc = context.getBean(JdbcTemplate::class.java)
            val mapper = context.getBean(ObjectMapper::class.java)
            jdbc.execute("CREATE TABLE registration_state (id CHAR(36) PRIMARY KEY, first_user_created BOOLEAN NOT NULL)")
            jdbc.update("INSERT INTO registration_state VALUES ('00000000-0000-0000-0000-000000000001', FALSE)")
            val auth = "/api/v1/auth"
            val adminOrganizations = "/api/v1/admin/organizations"
            val adminUsers = "/api/v1/admin/users"
            val password = "correct-horse-battery-123"

            fun csrf(session: MockHttpSession): String =
                mapper
                    .readTree(
                        mvc
                            .perform(get("$auth/csrf").session(session))
                            .andReturn()
                            .response.contentAsByteArray,
                    ).required("token")
                    .asString()

            fun profile(email: String) =
                """{"first_name":"Demo","last_name":"Test","address":"Gate 1","zip":"0001","city":"Oslo","phone":"+47 12345678","email":"$email"}"""

            fun register(email: String) {
                val guest = MockHttpSession()
                val response =
                    mvc
                        .perform(
                            post("$auth/register")
                                .session(guest)
                                .header("X-CSRF-TOKEN", csrf(guest))
                                .contentType("application/json")
                                .content("""{"password":"$password","profile":${profile(email)}}"""),
                        ).andReturn()
                        .response
                assertEquals(201, response.status)
            }

            fun loginStatus(
                email: String,
                secret: String = password,
            ): Pair<Int, MockHttpSession?> {
                val session = MockHttpSession()
                val response =
                    mvc
                        .perform(
                            post("$auth/login")
                                .session(session)
                                .header("X-CSRF-TOKEN", csrf(session))
                                .param("email", email)
                                .param("password", secret),
                        ).andReturn()
                return response.response.status to (response.request.session as? MockHttpSession)
            }

            register("master@example.test")
            register("member@example.test")
            val master = loginStatus("master@example.test").second!!
            val memberId = jdbc.queryForObject("SELECT id FROM app_users WHERE email = 'member@example.test'", String::class.java)!!
            val organizationId = "11111111-1111-4111-8111-111111111111"
            jdbc
                .update(
                    "INSERT INTO organizations (id,name,organization_number,locked) VALUES (?, ?, ?, FALSE)",
                    organizationId,
                    "Locked org",
                    "123456789",
                )
            jdbc.update(
                "INSERT INTO organization_memberships (id,organization_id,user_id,role) VALUES (UUID(),?, ?, NULL)",
                organizationId,
                memberId,
            )
            val memberSession = loginStatus("member@example.test").second!!

            assertEquals(
                200,
                mvc
                    .perform(
                        put("$adminOrganizations/$organizationId/lock")
                            .session(master)
                            .header("X-CSRF-TOKEN", csrf(master))
                            .contentType("application/json")
                            .content("""{"locked":true}"""),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(401, loginStatus("member@example.test").first)
            assertEquals(
                401,
                mvc
                    .perform(get("$auth/me").session(memberSession))
                    .andReturn()
                    .response.status,
            )

            assertEquals(
                200,
                mvc
                    .perform(
                        put("$adminOrganizations/$organizationId/lock")
                            .session(master)
                            .header("X-CSRF-TOKEN", csrf(master))
                            .contentType("application/json")
                            .content("""{"locked":false}"""),
                    ).andReturn()
                    .response.status,
            )
            val unlockedMemberSession = loginStatus("member@example.test").second!!
            assertEquals(
                204,
                mvc
                    .perform(
                        put("$adminUsers/$memberId/lock")
                            .session(master)
                            .header("X-CSRF-TOKEN", csrf(master))
                            .contentType("application/json")
                            .content("""{"locked":true}"""),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(401, loginStatus("member@example.test").first)
            assertEquals(
                401,
                mvc
                    .perform(get("$auth/me").session(unlockedMemberSession))
                    .andReturn()
                    .response.status,
            )

            assertEquals(
                204,
                mvc
                    .perform(
                        put("$adminUsers/$memberId/lock")
                            .session(master)
                            .header("X-CSRF-TOKEN", csrf(master))
                            .contentType("application/json")
                            .content("""{"locked":false}"""),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(204, loginStatus("member@example.test").first)

            val resetRequestSession = MockHttpSession()
            assertEquals(
                202,
                mvc
                    .perform(
                        post("$auth/password-reset/request")
                            .session(resetRequestSession)
                            .header("X-CSRF-TOKEN", csrf(resetRequestSession))
                            .contentType("application/json")
                            .content("""{"email":"member@example.test"}"""),
                    ).andReturn()
                    .response.status,
            )
            var storedResetRequest = 0
            repeat(30) {
                storedResetRequest =
                    jdbc.queryForObject(
                        "SELECT COUNT(*) FROM local_accounts WHERE user_id = ? AND reset_token_hash IS NOT NULL",
                        Int::class.java,
                        memberId,
                    )!!
                if (storedResetRequest > 0) return@repeat
                Thread.sleep(100)
            }
            assertEquals(1, storedResetRequest)

            val token = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32) { it.toByte() })
            val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.toByteArray()))
            jdbc.update(
                "UPDATE local_accounts SET reset_token_hash = ?, reset_requested_at = CURRENT_TIMESTAMP, reset_email = ? WHERE user_id = ?",
                hash,
                "member@example.test",
                memberId,
            )
            val newPassword = "brand-new-password-456"
            val confirmBody = """{"token":"$token","password":"$newPassword"}"""
            val resetConfirmSession = MockHttpSession()
            val resetConfirmCsrf = csrf(resetConfirmSession)
            assertEquals(
                204,
                mvc
                    .perform(
                        post("$auth/password-reset/confirm")
                            .session(resetConfirmSession)
                            .header("X-CSRF-TOKEN", resetConfirmCsrf)
                            .contentType("application/json")
                            .content(confirmBody),
                    ).andReturn()
                    .response.status,
            )
            assertEquals(401, loginStatus("member@example.test").first)
            assertEquals(204, loginStatus("member@example.test", newPassword).first)
            assertEquals(
                400,
                mvc
                    .perform(
                        post("$auth/password-reset/confirm")
                            .session(resetConfirmSession)
                            .header("X-CSRF-TOKEN", resetConfirmCsrf)
                            .contentType("application/json")
                            .content(confirmBody),
                    ).andReturn()
                    .response.status,
            )
        }
    }
}
