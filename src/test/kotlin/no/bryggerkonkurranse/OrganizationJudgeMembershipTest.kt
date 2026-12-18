package no.bryggerkonkurranse

import no.bryggerkonkurranse.entity.Organization
import no.bryggerkonkurranse.entity.OrganizationMembership
import no.bryggerkonkurranse.entity.User
import no.bryggerkonkurranse.model.OrganizationRole
import no.bryggerkonkurranse.repository.OrganizationRepository
import no.bryggerkonkurranse.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

class OrganizationJudgeMembershipTest {
    @Test
    fun `one judge can be a member of multiple organizations`() {
        val context: ConfigurableApplicationContext = startTestApplication("multiple-judge-organizations", "create-drop")
        context.use {
            val users = context.getBean(UserRepository::class.java)
            val organizations = context.getBean(OrganizationRepository::class.java)
            val transactions = TransactionTemplate(context.getBean(PlatformTransactionManager::class.java))

            val [judgeId, firstOrganizationId, secondOrganizationId] =
                transactions.execute {
                    val judge = users.saveAndFlush(User("Multi-org judge"))
                    val first = organizations.saveAndFlush(Organization("Judge Org One ${UUID.randomUUID()}", "123456789"))
                    val second = organizations.saveAndFlush(Organization("Judge Org Two ${UUID.randomUUID()}", "987654321"))
                    judge.organizations.add(OrganizationMembership(first, judge, OrganizationRole.JUDGE))
                    judge.organizations.add(OrganizationMembership(second, judge, OrganizationRole.JUDGE))
                    users.saveAndFlush(judge)
                    Triple(checkNotNull(judge.id), checkNotNull(first.id), checkNotNull(second.id))
                }

            transactions.executeWithoutResult {
                assertEquals(
                    listOf(judgeId),
                    users.findAllWithOrganizationRole(OrganizationRole.JUDGE, firstOrganizationId).mapNotNull { it.id },
                )
                assertEquals(
                    listOf(judgeId),
                    users.findAllWithOrganizationRole(OrganizationRole.JUDGE, secondOrganizationId).mapNotNull { it.id },
                )
            }
        }
    }
}
