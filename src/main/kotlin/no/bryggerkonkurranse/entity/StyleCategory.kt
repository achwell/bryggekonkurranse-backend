package no.bryggerkonkurranse.entity

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction

@Entity
@Table(name = "style_categories")
class StyleCategory(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "version_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val version: StyleGuidelineVersion,

    @field:Column(name = "category_number", nullable = false) val number: Int,

    @field:Column(nullable = false, length = 160) var name: String,
) : StyleRecord() {
    @OneToMany(mappedBy = "category", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("code")
    @BatchSize(size = 32)
    val styles: MutableList<BeerStyle> = mutableListOf()
}