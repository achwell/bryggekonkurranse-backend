package no.bryggerkonkurranse.entity

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.MapsId
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "local_accounts")
class LocalAccount(
    @field:Column(nullable = false, length = 255) var passwordHash: String,

    @field:MapsId
    @field:OneToOne(fetch = FetchType.LAZY, optional = false, cascade = [CascadeType.PERSIST])
    @field:JoinColumn(name = "user_id", nullable = false) val user: User,
) {
    @Column(length = 64, unique = true)
    var resetTokenHash: String? = null

    var resetRequestedAt: Instant? = null

    @Column(length = 254)
    var resetEmail: String? = null

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "user_id", length = 36)
    private var id: UUID? = null

    fun clearPasswordReset() {
        resetTokenHash = null
        resetRequestedAt = null
        resetEmail = null
    }
}
