package no.bryggerkonkurranse.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

class JudgingPanelJudgeValidatorTest {
    @Test
    fun `requires the minimum number of active judges in the organization`() {
        val organizationId = UUID.randomUUID()
        val judgeIds = setOf(UUID.randomUUID(), UUID.randomUUID())
        val judges =
            judgeIds.map { judgeId ->
                mockk<User> {
                    every { id } returns judgeId
                    every { judgeActive } returns true
                }
            }
        val users =
            mockk<UserRepository> {
                every { findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, organizationId, judgeIds) } returns judges
            }

        assertEquals(judges, JudgingPanelJudgeValidator(users).requireJudges(judgeIds, organizationId, minimum = 2))
        verify { users.findAllWithOrganizationRoleAndIdIn(OrganizationRole.JUDGE, organizationId, judgeIds) }
    }

    @Test
    fun `rejects duplicate ids and inactive new judges`() {
        val validator = JudgingPanelJudgeValidator(mockk(relaxed = true))
        val judgeId = UUID.randomUUID()
        val duplicate = assertThrows(ResponseStatusException::class.java) { validator.distinctIds(listOf(judgeId, judgeId)) }
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, duplicate.statusCode)

        val users =
            mockk<UserRepository> {
                every { findAllWithOrganizationRoleAndIdIn(any(), any(), any()) } returns
                    listOf(mockk { every { judgeActive } returns false })
            }
        val inactive =
            assertThrows(ResponseStatusException::class.java) {
                JudgingPanelJudgeValidator(users).requireJudges(setOf(judgeId), UUID.randomUUID(), requireActive = true)
            }
        assertEquals(HttpStatus.UNPROCESSABLE_CONTENT, inactive.statusCode)
    }
}
