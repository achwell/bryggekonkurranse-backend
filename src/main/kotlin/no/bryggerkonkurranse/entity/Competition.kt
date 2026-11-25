package no.bryggerkonkurranse.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.JoinTable
import jakarta.persistence.ManyToMany
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
import no.bryggerkonkurranse.model.JudgingStage
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "competitions")
class Competition(
    @field:ManyToOne(fetch = FetchType.LAZY)
    @field:JoinColumn(name = "organizer_id")
    @field:OnDelete(action = OnDeleteAction.SET_NULL) val organizer: User?,

    @field:Column(nullable = false, length = 160) var name: String,

    var eventDate: LocalDate?,

    @field:Column(columnDefinition = "TEXT") var description: String?,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    var id: UUID? = null
        protected set

    @Column(name = "judging_stages", nullable = false, length = 64)
    var judgingStages: String = JudgingStage.entries.joinToString(",") { it.name }

    @Column(name = "preliminary_advances", nullable = false)
    var preliminaryAdvances: Int = 1

    @Column(name = "category_final_advances", nullable = false)
    var categoryFinalAdvances: Int = 1

    @Column(name = "judging_started", nullable = false)
    var judgingStarted: Boolean = false

    fun stages(): List<JudgingStage> = judgingStages.split(",").map(JudgingStage::valueOf)

    @ManyToMany
    @JoinTable(
        name = "competition_style_versions",
        joinColumns = [JoinColumn(name = "competition_id")],
        inverseJoinColumns = [JoinColumn(name = "version_id")],
    )
    val styleVersions: MutableSet<StyleGuidelineVersion> = mutableSetOf()

    @ManyToMany
    @JoinTable(
        name = "competition_organizers",
        joinColumns = [JoinColumn(name = "competition_id")],
        inverseJoinColumns = [JoinColumn(name = "user_id")],
    )
    val coOrganizers: MutableSet<User> = mutableSetOf()
}
