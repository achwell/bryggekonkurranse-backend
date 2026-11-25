package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.LocalAccount
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface LocalAccountRepository : JpaRepository<LocalAccount, UUID> {
    @EntityGraph(attributePaths = ["user", "user.roles"])
    fun findAllByOrderByUserDisplayNameAsc(): List<LocalAccount>

    @EntityGraph(attributePaths = ["user", "user.roles"])
    fun findByUserId(userId: UUID): LocalAccount?

    @Query("select a.user.id from LocalAccount a where a.resetTokenHash = :hash")
    fun findUserIdByResetTokenHash(hash: String): UUID?

    @Query("select a.user.id from LocalAccount a where a.user.profile.email = :email")
    fun findUserIdByEmail(email: String): UUID?

    @EntityGraph(attributePaths = ["user", "user.roles"])
    @Query("select a from LocalAccount a where a.user.profile.email = :email")
    fun findByEmail(email: String): LocalAccount?
}
