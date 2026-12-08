package no.bryggerkonkurranse

import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.CompetitionWrite
import no.bryggerkonkurranse.model.JudgingRound
import no.bryggerkonkurranse.model.JudgingStage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.ObjectMapper

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class JacksonCollectionNullTest {
    private val context: ConfigurableApplicationContext = startTestApplication("jackson-collections", "create-drop")
    private val mapper = context.getBean(ObjectMapper::class.java)

    @org.junit.jupiter.api.AfterAll
    fun close() = context.close()

    @Test
    fun `explicit null and missing collection and map fields deserialize to empty defaults`() {
        val nullCollections =
            mapper.readValue(
                """{"name":"Test","styleVersionIds":null,"styleCategorySelections":null,"fieldValues":null}""",
                CompetitionWrite::class.java,
            )
        assertEquals(emptyList<Any>(), nullCollections.styleVersionIds)
        assertEquals(emptyList<Any>(), nullCollections.styleCategorySelections)

        val missingCollections = mapper.readValue("""{"name":"Test"}""", CompetitionWrite::class.java)
        assertEquals(emptyList<Any>(), missingCollections.styleVersionIds)
        assertEquals(JudgingStage.entries, missingCollections.judgingStages)
        assertEquals(CompetitionStatus.PLANNING, missingCollections.status)

        val nullMap =
            mapper.readValue(
                """{"name":"Test","styleId":"00000000-0000-0000-0000-000000000001","fieldValues":null}""",
                BeerEntryWrite::class.java,
            )
        assertEquals(emptyMap<Any, Any>(), nullMap.fieldValues)
        val missingMap =
            mapper.readValue(
                """{"name":"Test","styleId":"00000000-0000-0000-0000-000000000001"}""",
                BeerEntryWrite::class.java,
            )
        assertEquals(emptyMap<Any, Any>(), missingMap.fieldValues)
    }

    @Test
    fun `response collection properties serialize as collections rather than null`() {
        val response = mapper.writeValueAsString(CompetitionWrite("Test"))
        assertFalse(response.contains("\"styleVersionIds\":null"))
        assertFalse(response.contains("\"styleCategorySelections\":null"))
        assertFalse(response.contains("\"judgingStages\":null"))
    }

    @Test
    fun `null elements in non-nullable collections are rejected`() {
        assertThrows(Exception::class.java) {
            mapper.readValue(
                """{"id":"00000000-0000-0000-0000-000000000001","siteId":"00000000-0000-0000-0000-000000000002","stage":"PRELIMINARY","name":"Round","closed":false,"entryIds":[null]}""",
                JudgingRound::class.java,
            )
        }
    }
}
