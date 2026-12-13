package no.bryggerkonkurranse.entity

import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

@Entity
@Table(name = "organizations")
class Organization(
    @Column(nullable = false, unique = true, length = 160) var name: String,
    @Column(name = "organization_number", nullable = false, unique = true, length = 9) var organizationNumber: String,
    @Column(name = "logo_data_url", columnDefinition = "LONGTEXT") var logoDataUrl: String? = null,
) {
    @Column(nullable = false)
    var locked: Boolean = false

    @Id @GeneratedValue(strategy = GenerationType.UUID) @JdbcTypeCode(SqlTypes.CHAR) @Column(length = 36)
    var id: UUID? = null
        protected set
}
