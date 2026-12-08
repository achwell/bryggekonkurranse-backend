package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.StyleGuidelineVersion
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface StyleGuidelineVersionRepository : JpaRepository<StyleGuidelineVersion, UUID> {
    fun findFirstByGuidelineIdOrderByLabelDesc(guidelineId: UUID): StyleGuidelineVersion?

    fun findAllByGuidelineIdOrderByLabelDesc(guidelineId: UUID): List<StyleGuidelineVersion>

    fun findByGuidelineIdAndId(
        guidelineId: UUID,
        id: UUID,
    ): StyleGuidelineVersion?

    fun existsByGuidelineIdAndLabel(
        guidelineId: UUID,
        label: String,
    ): Boolean

    fun existsByGuidelineIdAndLabelAndIdNot(
        guidelineId: UUID,
        label: String,
        id: UUID,
    ): Boolean
}
