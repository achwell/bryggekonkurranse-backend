package no.bryggerkonkurranse.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

class ListPageQueryTest {
    @Test
    fun `rejects excessively high page indexes`() {
        for (page in listOf(10_001)) {
            val failure =
                assertThrows(ResponseStatusException::class.java) { ListPageQuery(page).pageable(mapOf("name" to "name"), "name") }
            assertEquals(HttpStatus.BAD_REQUEST, failure.statusCode)
        }
    }

    @Test
    fun `normalizes negative page indexes to zero`() {
        assertEquals(0, ListPageQuery(-1).pageIndex())
    }

    @Test
    fun `accepts the configured highest page index`() {
        assertEquals(10_000, ListPageQuery(10_000).pageIndex())
    }
}
