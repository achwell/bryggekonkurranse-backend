package no.bryggerkonkurranse.service

import no.bryggerkonkurranse.model.BeerEntryWrite
import no.bryggerkonkurranse.model.BeverageType
import no.bryggerkonkurranse.model.Carbonation
import no.bryggerkonkurranse.model.Sweetness
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDate
import java.util.UUID

class BeerEntryMeasurementServiceTest {
    private val service = BeerEntryMeasurementService()

    @Test
    fun `requires and records beer measurements`() {
        val brewDate = LocalDate.of(2026, 6, 1)
        val body = BeerEntryWrite(name = "Beer", styleId = UUID.randomUUID(), abv = 5.0, ibu = 30.0, ebc = 12.0, brewDate = brewDate)

        val measurements = service.measurements(body, BeverageType.BEER, required = true)

        assertEquals(5.0, measurements?.abv)
        assertEquals(30.0, measurements?.ibu)
        assertEquals(12.0, measurements?.ebc)
        assertEquals(brewDate, measurements?.brewDate)
    }

    @Test
    fun `requires and records mead measurements`() {
        val productionDate = LocalDate.of(2026, 6, 1)
        val body =
            BeerEntryWrite(
                name = "Mead",
                styleId = UUID.randomUUID(),
                abv = 8.0,
                productionDate = productionDate,
                sweetness = Sweetness.SWEET,
                carbonation = Carbonation.STILL,
            )

        val measurements = service.measurements(body, BeverageType.MEAD, required = true)

        assertEquals(productionDate, measurements?.productionDate)
        assertEquals(Sweetness.SWEET, measurements?.sweetness)
        assertEquals(Carbonation.STILL, measurements?.carbonation)
    }

    @Test
    fun `keeps existing measurements when update omits them`() {
        val body = BeerEntryWrite(name = "Beer", styleId = UUID.randomUUID())

        assertNull(service.measurements(body, BeverageType.BEER, required = false))
    }

    @Test
    fun `rejects incomplete required measurements`() {
        val body = BeerEntryWrite(name = "Beer", styleId = UUID.randomUUID(), abv = 5.0)

        val failure =
            assertThrows(ResponseStatusException::class.java) {
                service.measurements(body, BeverageType.BEER, required = true)
            }

        assertEquals(HttpStatus.BAD_REQUEST, failure.statusCode)
    }
}
