package no.bryggerkonkurranse.entity

import jakarta.persistence.CollectionTable
import jakarta.persistence.Column
import jakarta.persistence.ElementCollection
import jakarta.persistence.Embedded
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToMany
import jakarta.persistence.FetchType
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import no.bryggerkonkurranse.model.JudgeQualification
import no.bryggerkonkurranse.model.ProfilePictureSource
import no.bryggerkonkurranse.model.Role
import org.hibernate.annotations.DynamicUpdate
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import org.springframework.security.core.authority.SimpleGrantedAuthority
import java.util.UUID

@Entity
@DynamicUpdate
@Table(name = "app_users", uniqueConstraints = [UniqueConstraint(name = "uq_app_users_email", columnNames = ["email"])])
class User(
    @field:Column(nullable = false, length = 255) var displayName: String,
    @field:Embedded var profile: ProfileFields? = null,
) {
    @field:Column(name = "judge_active", nullable = false)
    var judgeActive: Boolean = true

    @field:Column(nullable = false)
    var locked: Boolean = false

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    var id: UUID? = null
        protected set

    @ElementCollection
    @CollectionTable(name = "user_roles", joinColumns = [JoinColumn(name = "user_id")])
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    var roles: MutableSet<Role> = mutableSetOf()
        protected set

    @OneToMany(mappedBy = "user", cascade = [jakarta.persistence.CascadeType.ALL], orphanRemoval = true, fetch = FetchType.LAZY)
    val organizations: MutableSet<OrganizationMembership> = mutableSetOf()

    @ElementCollection
    @CollectionTable(name = "user_judge_qualifications", joinColumns = [JoinColumn(name = "user_id")])
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "qualification", nullable = false, length = 16)
    val judgeQualifications: MutableSet<JudgeQualification> = mutableSetOf()

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var profilePictureSource: ProfilePictureSource = ProfilePictureSource.NONE

    fun effectiveJudgeQualifications(): List<JudgeQualification> =
        judgeQualifications
            .filter { it != JudgeQualification.NOT_CERTIFIED }
            .sorted()
            .ifEmpty { listOf(JudgeQualification.NOT_CERTIFIED) }

    fun breweryDisplayName(): String = profile?.breweryName?.trim()?.takeIf(String::isNotEmpty) ?: displayName

    fun isMaster(): Boolean = Role.MASTER in roles

    fun roleAuthorities(): List<SimpleGrantedAuthority> = roles.map { SimpleGrantedAuthority("ROLE_${it.code}") }
}
