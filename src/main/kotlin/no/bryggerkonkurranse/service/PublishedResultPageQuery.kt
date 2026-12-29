package no.bryggerkonkurranse.service

import org.springframework.data.domain.PageRequest

internal data class PublishedResultPageQuery(
    val pageable: PageRequest,
    val search: String,
    val sort: String,
    val descending: Boolean,
) {
    companion object {
        private val supportedSorts = setOf("rank", "name", "score")

        fun create(
            page: Int,
            size: Int,
            search: String,
            sort: String,
            direction: String,
        ) = PublishedResultPageQuery(
            pageable = PageRequest.of(ListPageQuery(page).pageIndex(), size.coerceIn(1, 100)),
            search = search.trim(),
            sort = sort.takeIf { it in supportedSorts } ?: "rank",
            descending = direction.equals("desc", ignoreCase = true),
        )
    }
}
