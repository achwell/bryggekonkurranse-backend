package no.bryggerkonkurranse

import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingStage
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.model.ProfilePictureSource
import no.bryggerkonkurranse.model.Role
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.ObjectMapper

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EnumCodeContractTest {
    private val roleCodes =
        mapOf(
            Role.BREWER to "BREWER",
            Role.MASTER to "MASTER",
        )
    private val organizationRoleCodes = OrganizationRole.entries.associateWith { it.name }
    private val pictureCodes =
        mapOf(
            ProfilePictureSource.CUSTOM to "CUSTOM",
            ProfilePictureSource.NONE to "NONE",
        )

    private lateinit var context: ConfigurableApplicationContext

    @BeforeAll
    fun startApplication() {
        context =
            startTestApplication(
                "enum-contract",
                "create-drop",
                "--springdoc.api-docs.enabled=true",
                "--springdoc.api-docs.path=/v3/api-docs",
            )
    }

    @AfterAll
    fun stopApplication() {
        if (::context.isInitialized) context.close()
    }

    @Test
    fun `Jackson reads and writes the published enum codes`() {
        val mapper = context.getBean(ObjectMapper::class.java)
        assertEquals(roleCodes.keys, Role.entries.toSet())
        assertEquals(OrganizationRole.entries.toSet(), organizationRoleCodes.keys)
        assertEquals(pictureCodes.keys, ProfilePictureSource.entries.toSet())
        roleCodes.forEach { [role, code] -> assertJsonCode(mapper, role, code) }
        organizationRoleCodes.forEach { [role, code] -> assertJsonCode(mapper, role, code) }
        pictureCodes.forEach { [source, code] -> assertJsonCode(mapper, source, code) }
    }

    @Test
    fun `OpenAPI publishes reusable enum schemas and required references`() {
        val response =
            MockMvcBuilders
                .webAppContextSetup(context as WebApplicationContext)
                .build()
                .perform(get("/v3/api-docs"))
                .andReturn()
                .response
        assertEquals(200, response.status)
        val document = context.getBean(ObjectMapper::class.java).readTree(response.contentAsByteArray)
        val schemas = document.at("/components/schemas")
        assertEquals(roleCodes.values.toList(), schemas.at("/Role/enum").toList().map { it.asString() })
        assertEquals(pictureCodes.values.toList(), schemas.at("/ProfilePictureSource/enum").toList().map { it.asString() })
        assertEquals(CompetitionStatus.entries.map { it.name }, schemas.at("/CompetitionStatus/enum").toList().map { it.asString() })
        assertEquals(JudgingStage.entries.map { it.name }, schemas.at("/JudgingStage/enum").toList().map { it.asString() })
        val competitionWrite = schemas.at("/CompetitionWrite")
        assertTrue(competitionWrite.at("/required").any { it.asString() == "status" })
        assertEquals("PLANNING", competitionWrite.at("/properties/status/default").asString())
        assertEquals(
            "#/components/schemas/CompetitionStatus",
            competitionWrite.at($$"/properties/status/$ref").asString(),
        )
        assertEquals("array", schemas.at("/Profile/properties/roles/type").asString())
        assertEquals("#/components/schemas/Role", schemas.at($$"/Profile/properties/roles/items/$ref").asString())
        assertEquals(
            "#/components/schemas/ProfilePictureSource",
            schemas.at($$"/Profile/properties/pictureSource/$ref").asString(),
        )
        val preference = schemas.at("/ProfilePicturePreference/properties/source")
        val pictureSourceRef = "#/components/schemas/ProfilePictureSource"
        assertTrue(
            preference.path($$"$ref").asString() == pictureSourceRef ||
                preference.path("oneOf").any { it.path($$"$ref").asString() == pictureSourceRef },
        )
        assertTrue(
            schemas
                .at("/Profile/required")
                .toList()
                .map { it.asString() }
                .containsAll(listOf("roles", "pictureSource")),
        )
        assertTrue(schemas.at("/ProfilePicturePreference/required").any { it.asString() == "source" })
    }

    @Test
    fun `Hibernate stores and reloads the published enum codes`() {
        val users = context.getBean(UserRepository::class.java)
        val jdbc = context.getBean(JdbcTemplate::class.java)
        val transactions = TransactionTemplate(context.getBean(PlatformTransactionManager::class.java))

        pictureCodes.forEach { [source, code] ->
            val user = User("Enum contract $code")
            user.roles.addAll(roleCodes.keys)
            user.profilePictureSource = source
            val id = checkNotNull(users.saveAndFlush(user).id)

            assertEquals(
                roleCodes.values.toSet(),
                jdbc.queryForList("select role from user_roles where user_id = ?", String::class.java, id.toString()).toSet(),
            )
            assertEquals(
                code,
                jdbc.queryForObject("select profile_picture_source from app_users where id = ?", String::class.java, id.toString()),
            )

            transactions.executeWithoutResult {
                val loaded = users.findById(id).orElseThrow()
                assertEquals(roleCodes.keys, loaded.roles)
                assertEquals(source, loaded.profilePictureSource)
            }
        }
    }

    @Test
    fun `Spring Security uses the published role authorities`() {
        roleCodes.forEach { [role, code] ->
            val user = User("Authority contract")
            user.roles.add(role)
            assertEquals(listOf("ROLE_$code"), user.roleAuthorities().map { it.authority })
        }
    }

    private inline fun <reified E : Enum<E>> assertJsonCode(
        mapper: ObjectMapper,
        value: E,
        code: String,
    ) {
        val json = "\"$code\""
        assertEquals(json, mapper.writeValueAsString(value))
        assertEquals(value, mapper.readValue(json, E::class.java))
    }
}
