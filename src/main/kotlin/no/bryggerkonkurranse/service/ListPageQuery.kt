package no.bryggerkonkurranse.service

import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

data class ListPageQuery(
    val page: Int = 0,
    val size: Int = 25,
    val sort: String = "name",
    val direction: String = "asc",
    val search: String = "",
) {
    fun pageable(
        fields: Map<String, String>,
        default: String,
    ): Pageable {
        val pageIndex = pageIndex()
        val property = fields[sort] ?: fields.getValue(default)
        val order = if (direction.equals("desc", ignoreCase = true)) Sort.Direction.DESC else Sort.Direction.ASC
        return PageRequest.of(pageIndex, size.coerceIn(1, 100), Sort.by(order, property))
    }

    fun pageIndex(): Int {
        if (page > MAX_PAGE_INDEX) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Page is out of range")
        return page.coerceAtLeast(0)
    }

    companion object {
        private const val MAX_PAGE_INDEX = 10_000
    }
}
