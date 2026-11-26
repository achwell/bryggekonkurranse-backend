package no.bryggerkonkurranse

import jakarta.servlet.Filter
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.SpringApplication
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

class AdminUsersAccessTest {
    @Test
    fun `user management requires a current admin account`() {
        SpringApplication.run(
            BryggerkonkurranseApplication::class.java,
            "--spring.config.location=classpath:/application.yaml",
            "--spring.datasource.url=jdbc:h2:mem:admin-users;MODE=MariaDB",
            "--spring.datasource.driver-class-name=org.h2.Driver",
            "--spring.datasource.username=sa",
            "--spring.datasource.password=",
            "--spring.jpa.hibernate.ddl-auto=create-drop",
            "--spring.liquibase.enabled=false",
            "--server.port=-1",
        ).use { context ->
            val mvc = MockMvcBuilders.webAppContextSetup(context as WebApplicationContext)
                .addFilter<DefaultMockMvcBuilder>(
                    context.getBean("springSecurityFilterChain", Filter::class.java), "/*",
                )
                .build()
            val jdbc = context.getBean(JdbcTemplate::class.java)
            jdbc.execute("CREATE TABLE registration_state (id CHAR(36) PRIMARY KEY, first_user_created BOOLEAN NOT NULL)")
            jdbc.update("INSERT INTO registration_state VALUES ('00000000-0000-0000-0000-000000000001', FALSE)")
            val mapper = context.getBean(ObjectMapper::class.java)
            for ((language, expected) in listOf(
                "en" to "Sign in", "en-GB" to "Sign in", "EN_us" to "Sign in",
                "nb" to "Logg inn", "nb-NO" to "Logg inn", "no" to "Logg inn",
                "nn-NO" to "Logg inn", "fr" to "Logg inn", "enough" to "Logg inn",
                "en--GB" to "Logg inn",
            )) {
                val response = mvc.perform(get("/api/v1/messages/$language")).andReturn().response
                assertEquals(200, response.status)
                val catalog = mapper.readTree(response.contentAsByteArray)
                assertEquals(expected, catalog.required("common").required("signIn").asString())
                assertTrue(catalog.required("backend").required("pdf").isObject)
            }
            assertEquals(400, mvc.perform(get("/api/v2/messages/en")).andReturn().response.status)
            val auth = "/api/v1/auth"
            val users = "/api/v1/admin/users"
            fun profile(email: String) = """
                {"first_name":"Ola","last_name":"Nordmann","address":"Gate 1","zip":"0001",
                 "city":"Oslo","phone":"12345678","email":"$email"}
            """.trimIndent()

            fun csrf(session: MockHttpSession): String {
                val response = mvc.perform(get("$auth/csrf").session(session)).andReturn().response
                assertEquals(200, response.status)
                return mapper.readTree(response.contentAsByteArray).required("token").asString()
            }

            fun registration(email: String) =
                """{"password":"test-password","profile":${profile(email)}}"""

            fun login(email: String): MockHttpSession {
                val session = MockHttpSession()
                val result = mvc.perform(
                    post("$auth/login").session(session).header("X-CSRF-TOKEN", csrf(session))
                        .param("email", email).param("password", "test-password"),
                ).andReturn()
                assertEquals(204, result.response.status)
                return result.request.session as MockHttpSession
            }

            assertEquals(401, mvc.perform(get(users)).andReturn().response.status)
            val guest = MockHttpSession()
            for (phone in listOf("1234567", "123456789", "1234abcd", "+4712345678")) {
                val invalid = registration("invalid@example.test").replace("12345678", phone)
                assertEquals(
                    400, mvc.perform(
                        post("$auth/register").session(guest).header("X-CSRF-TOKEN", csrf(guest))
                            .contentType("application/json").content(invalid),
                    ).andReturn().response.status,
                )
            }
            assertEquals(
                201, mvc.perform(
                    post("$auth/register").session(guest).header("X-CSRF-TOKEN", csrf(guest))
                        .contentType("application/json").content(registration("Admin-Test@example.test")),
                ).andReturn().response.status,
            )
            val admin = login("admin-test@example.test")
            val invalidProfile = profile("admin-test@example.test").replace("12345678", "1234567")
            assertEquals(
                400, mvc.perform(
                    put("$auth/me").session(admin).header("X-CSRF-TOKEN", csrf(admin))
                        .contentType("application/json").content(invalidProfile),
                ).andReturn().response.status,
            )
            assertEquals(
                400, mvc.perform(
                    post(users).session(admin).header("X-CSRF-TOKEN", csrf(admin))
                        .contentType("application/json")
                        .content(registration("invalid-admin@example.test").replace("12345678", "1234567")),
                ).andReturn().response.status,
            )
            val creation = registration("brewer-test@example.test")
            assertEquals(
                403, mvc.perform(post(users).session(admin).contentType("application/json").content(creation))
                    .andReturn().response.status,
            )
            assertEquals(
                201, mvc.perform(
                    post(users).session(admin).header("X-CSRF-TOKEN", csrf(admin))
                        .contentType("application/json").content(creation),
                ).andReturn().response.status,
            )
            assertEquals(
                409, mvc.perform(
                    post("$auth/register").session(guest).header("X-CSRF-TOKEN", csrf(guest))
                        .contentType("application/json").content(registration("BREWER-TEST@example.test")),
                ).andReturn().response.status,
            )
            val brewer = login("Brewer-Test@Example.test")
            val listing = mvc.perform(get(users).session(admin)).andReturn().response
            assertEquals(200, listing.status)
            assertFalse(listing.contentAsString.contains("password", ignoreCase = true))
            assertFalse(listing.contentAsString.contains("username", ignoreCase = true))
            val listed = mapper.readTree(listing.contentAsByteArray).toList()
            val first = listed.single { it.required("profile").required("email").asString() == "admin-test@example.test" }
            assertEquals(listOf("ADMIN"), first.required("roles").toList().map { it.asString() })
            val second = listed.single { it.required("profile").required("email").asString() == "brewer-test@example.test" }
            assertEquals(listOf("BREWER"), second.required("roles").toList().map { it.asString() })
            val id = UUID.fromString(second.required("id").asString())
            assertEquals(403, mvc.perform(get(users).session(brewer)).andReturn().response.status)
            assertEquals(
                400, mvc.perform(
                    put("$users/$id").session(admin).header("X-CSRF-TOKEN", csrf(admin))
                        .contentType("application/json")
                        .content("""{"profile":${profile("brewer-test@example.test").replace("12345678", "1234567")},"roles":["BREWER"]}"""),
                ).andReturn().response.status,
            )

            assertEquals(
                204, mvc.perform(
                    put("$users/$id").session(admin).header("X-CSRF-TOKEN", csrf(admin))
                        .contentType("application/json").content("""{"profile":${profile("brewer-test@example.test")},"roles":["ADMIN","BREWER"]}"""),
                ).andReturn().response.status,
            )
            assertEquals(200, mvc.perform(get(users).session(brewer)).andReturn().response.status)

            assertEquals(
                204, mvc.perform(
                    put("$users/$id").session(admin).header("X-CSRF-TOKEN", csrf(admin))
                        .contentType("application/json").content("""{"profile":${profile("brewer-test@example.test")},"roles":["BREWER"]}"""),
                ).andReturn().response.status,
            )
            assertEquals(403, mvc.perform(get(users).session(brewer)).andReturn().response.status)
            assertEquals(
                204, mvc.perform(delete("$users/$id").session(admin).header("X-CSRF-TOKEN", csrf(admin)))
                    .andReturn().response.status,
            )
            assertEquals(
                201, mvc.perform(
                    post(users).session(admin).header("X-CSRF-TOKEN", csrf(admin))
                        .contentType("application/json").content(creation),
                ).andReturn().response.status,
            )
            assertEquals(401, mvc.perform(get(users).session(brewer)).andReturn().response.status)
        }
    }
}
