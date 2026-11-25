package no.bryggerkonkurranse.repository

import no.bryggerkonkurranse.entity.BeerStyle
import no.bryggerkonkurranse.model.BaseStyleChoice
import no.bryggerkonkurranse.model.EntryStyleOption
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import java.util.UUID

interface EntryStyleRepository : Repository<BeerStyle, UUID> {
    fun findStyleById(id: UUID): BeerStyle?

    @Query(
        """
        select s from BeerStyle s
        where s.category.version.id = :versionId and s.category.number = :categoryNumber and s.code = :code
        """,
    )
    fun findByStyleReference(versionId: UUID, categoryNumber: Int, code: String): BeerStyle?

    @Query(
        """
        select new no.bryggerkonkurranse.model.BaseStyleChoice(s.id, c.number, s.code, s.name, v.label)
        from BeerStyle s join s.category c join c.version v
        where v.guideline.id = (select original.guideline.id from StyleGuidelineVersion original where original.id = :versionId)
        order by v.label desc, c.number, s.code
        """,
    )
    fun baseStyles(versionId: UUID): List<BaseStyleChoice>

    @Query(
        """
        select new no.bryggerkonkurranse.model.EntryStyleOption(
            s.id, v.id, g.name, v.label, c.number, c.name, s.code, s.name, g.beverageType,
            s.vitals.abvMin, s.vitals.abvMax, s.vitals.ibuMin, s.vitals.ibuMax, s.vitals.ebcMin, s.vitals.ebcMax
        )
        from BeerStyle s join s.category c join c.version v join v.guideline g
        where v.id in :versionIds
        order by case when g.id = :defaultId then 0 else 1 end, g.name, c.number, s.code
        """,
    )
    fun listForVersions(versionIds: Set<UUID>, defaultId: UUID?): List<EntryStyleOption>

    @Query(
        """
        select new no.bryggerkonkurranse.model.EntryStyleOption(
            s.id, v.id, g.name, v.label, c.number, c.name, s.code, s.name, g.beverageType,
            s.vitals.abvMin, s.vitals.abvMax, s.vitals.ibuMin, s.vitals.ibuMax, s.vitals.ebcMin, s.vitals.ebcMax
        )
        from BeerStyle s join s.category c join c.version v join v.guideline g
        where s.id = :styleId and v.id in :versionIds
        """,
    )
    fun findForVersions(styleId: UUID, versionIds: Set<UUID>): EntryStyleOption?
}
