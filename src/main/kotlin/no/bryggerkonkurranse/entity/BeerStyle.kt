package no.bryggerkonkurranse.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OrderColumn
import jakarta.persistence.Table
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import java.time.LocalDate

@Entity
@Table(name = "beer_styles")
class BeerStyle(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "category_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) var category: StyleCategory,
    @field:Column(name = "style_code", nullable = false, length = 16) var code: String,
    @field:Column(nullable = false, length = 160) var name: String,
    var updated: LocalDate?,
    @field:Column(columnDefinition = "TEXT") var updatedNotes: String?,
    @field:Column(columnDefinition = "TEXT") var notes: String?,
    @field:Embedded var vitals: StyleVitals?,
    @field:Embedded var profile: StyleProfile?,
) : StyleRecord() {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "version_id", nullable = false)
    var version: StyleGuidelineVersion = category.version

    @ElementCollection
    @CollectionTable(name = "style_entry_fields", joinColumns = [JoinColumn(name = "style_id")])
    @OrderColumn(name = "field_order")
    @BatchSize(size = 32)
    var entryFields: MutableList<StyleFieldDefinition> = mutableListOf()
}
