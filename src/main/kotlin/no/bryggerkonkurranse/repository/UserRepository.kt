package no.bryggerkonkurranse.repository

import jakarta.persistence.LockModeType
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.Role
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface UserRepository : JpaRepository<User, UUID> {
    @Query("select u from User u join u.roles role where role = :role order by u.displayName, u.id")
    fun findAllWithRole(role: Role): List<User>

    @Query("select u from User u join u.roles role where role = :role and u.id in :ids")
    fun findAllWithRoleAndIdIn(
        role: Role,
        ids: Collection<UUID>,
    ): List<User>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    fun lockById(id: UUID): User?
}
