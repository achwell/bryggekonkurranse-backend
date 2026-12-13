package no.bryggerkonkurranse.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Embeddable
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.JoinTable
import jakarta.persistence.ManyToMany
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import no.bryggerkonkurranse.model.CompetitionStatus
import no.bryggerkonkurranse.model.JudgingStage
import org.hibernate.annotations.Bag
import org.hibernate.annotations.BatchSize
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import org.hibernate.type.SqlTypes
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
    var registrationDeadline: LocalDate? = null,
    @field:Column(nullable = false) var shareCategoryReviews: Boolean = false,
    @field:Column(nullable = false) var showJudgeNames: Boolean = false,
    @field:Enumerated(EnumType.STRING)
    @field:JdbcTypeCode(SqlTypes.VARCHAR)
    @field:Column(nullable = false, length = 16)
    var status: CompetitionStatus = CompetitionStatus.PLANNING,
    @field:ManyToOne(fetch = FetchType.LAZY)
    @field:JoinColumn(name = "organization_id")
    var organization: Organization? = null,
    @field:Column(name = "open_to_all_brewers", nullable = false)
    var openToAllBrewers: Boolean = false,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    var id: UUID? = null
        protected set

    @ElementCollection
    @CollectionTable(name = "competition_judging_stages", joinColumns = [JoinColumn(name = "competition_id")])
    @Bag
    @BatchSize(size = 32)
    private val judgingStageSettings: MutableList<CompetitionJudgingStage> = mutableListOf()

    @Column(name = "judging_started", nullable = false)
    var judgingStarted: Boolean = false

    fun stages(): List<JudgingStage> = judgingStageSettings.filter { it.position != null }.sortedBy { it.position }.map { it.stage }

    fun advances(stage: JudgingStage): Int = checkNotNull(judgingStageSettings.first { it.stage == stage }.advanceCount)

    fun configureStages(
        stages: List<JudgingStage>,
        preliminaryAdvances: Int,
        categoryFinalAdvances: Int,
    ) {
        judgingStageSettings.clear()
        judgingStageSettings.addAll(
            JudgingStage.entries.map { stage ->
                val position = stages.indexOf(stage).takeIf { it >= 0 }?.plus(1)
                val advances =
                    when (stage) {
                        JudgingStage.PRELIMINARY -> preliminaryAdvances
                        JudgingStage.CATEGORY_FINAL -> categoryFinalAdvances
                        JudgingStage.OVERALL_FINAL -> null
                    }
                CompetitionJudgingStage(stage, position, advances)
            },
        )
    }

    @ManyToMany
    @JoinTable(
        name = "competition_style_versions",
        joinColumns = [JoinColumn(name = "competition_id")],
        inverseJoinColumns = [JoinColumn(name = "version_id")],
    )
    val styleVersions: MutableSet<StyleGuidelineVersion> = mutableSetOf()

    @ElementCollection
    @CollectionTable(name = "competition_style_categories", joinColumns = [JoinColumn(name = "competition_id")])
    @BatchSize(size = 32)
    val styleCategories: MutableSet<CompetitionStyleCategory> = mutableSetOf()

    @ManyToMany
    @JoinTable(
        name = "competition_organizers",
        joinColumns = [JoinColumn(name = "competition_id")],
        inverseJoinColumns = [JoinColumn(name = "user_id")],
    )
    val coOrganizers: MutableSet<User> = mutableSetOf()
}

@Embeddable
data class CompetitionStyleCategory(
    @field:JdbcTypeCode(SqlTypes.CHAR)
    @field:Column(nullable = false, length = 36) val versionId: UUID,
    @field:Column(nullable = false) val categoryNumber: Int,
)
