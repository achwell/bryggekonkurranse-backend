package no.bryggerkonkurranse.entity

import jakarta.persistence.*
import no.bryggerkonkurranse.model.OrganizationRole
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

@Entity
@Table(name="organization_memberships", uniqueConstraints=[UniqueConstraint(columnNames=["organization_id","user_id","role"])])
class OrganizationMembership(
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="organization_id", nullable=false) val organization: Organization,
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id", nullable=false) val user: User,
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) @Column(length=16) val role: OrganizationRole?,
) {
    @Id @GeneratedValue(strategy=GenerationType.UUID) @JdbcTypeCode(SqlTypes.CHAR) @Column(length=36)
    var id: UUID? = null
        protected set
}
