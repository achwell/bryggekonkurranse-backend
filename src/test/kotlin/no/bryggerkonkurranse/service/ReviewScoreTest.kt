package no.bryggerkonkurranse.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReviewScoreTest {
    @Test
    fun `compares averages exactly when review counts differ`() {
        val sameAverage = ReviewScore(listOf(40, 42))
        val singleReview = ReviewScore(listOf(41))

        assertEquals(0, sameAverage.compareTo(singleReview))
        assertEquals(41.0, sameAverage.average())
    }

    @Test
    fun `rounds displayed average to the nearest hundredth`() {
        assertEquals(40.5, ReviewScore(listOf(40, 41)).average())
        assertEquals(40.33, ReviewScore(listOf(40, 40, 41)).average())
    }
}
