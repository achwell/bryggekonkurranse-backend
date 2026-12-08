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
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction

@Entity
@Table(name = "style_guideline_versions")
class StyleGuidelineVersion(
    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "guideline_id", nullable = false)
    @field:OnDelete(action = OnDeleteAction.CASCADE) val guideline: StyleGuideline,
    @field:Column(nullable = false, length = 80) var label: String,
) : StyleRecord() {
    @OneToMany(mappedBy = "version", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("number")
    val categories: MutableList<StyleCategory> = mutableListOf()
}
