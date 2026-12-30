package no.bryggerkonkurranse.service

internal class ReviewScore(
    scores: List<Int>,
) : Comparable<ReviewScore> {
    val count: Int = scores.size
    private val total: Long = scores.sumOf(Int::toLong)

    init {
        require(count > 0) { "A review score requires at least one review" }
    }

    override fun compareTo(other: ReviewScore): Int = (total * other.count).compareTo(other.total * count)

    fun average(): Double = ((total * 100 + count / 2) / count) / 100.0
}
