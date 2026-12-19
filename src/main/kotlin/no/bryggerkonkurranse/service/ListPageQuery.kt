package no.bryggerkonkurranse.service

import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort

data class ListPageQuery(
    val page: Int = 0,
    val size: Int = 25,
    val sort: String = "name",
    val direction: String = "asc",
    val search: String = "",
) {
    fun pageable(fields: Map<String, String>, default: String): Pageable {
        val property = fields[sort] ?: fields.getValue(default)
        val order = if (direction.equals("desc", ignoreCase = true)) Sort.Direction.DESC else Sort.Direction.ASC
        return PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, 100), Sort.by(order, property))
    }
}
