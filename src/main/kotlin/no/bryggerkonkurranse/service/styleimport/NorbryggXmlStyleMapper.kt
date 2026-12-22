package no.bryggerkonkurranse.service.styleimport

import no.bryggerkonkurranse.model.BeerStyleData
import no.bryggerkonkurranse.model.StyleProfileData
import no.bryggerkonkurranse.model.StyleVitalsData
import org.w3c.dom.Element
import java.time.LocalDate

internal object NorbryggXmlStyleMapper {
    fun map(style: Element): BeerStyleData =
        BeerStyleData(
            code = style.norbryggRequiredText("style_letter"),
            name = style.norbryggRequiredText("name"),
            updated = style.norbryggText("updated")?.let(LocalDate::parse),
            updatedNotes = style.norbryggText("updated_notes"),
            notes = style.norbryggText("notes"),
            vitals =
                style.norbryggChildren("vitals").singleOrNull()?.let { vitals ->
                    fun number(name: String) = vitals.norbryggText(name)?.toDouble()
                    StyleVitalsData(
                        ogMin = number("og_min"),
                        ogMax = number("og_max"),
                        fgMin = number("fg_min"),
                        fgMax = number("fg_max"),
                        abvMin = number("abv_min"),
                        abvMax = number("abv_max"),
                        ibuMin = number("ibu_min"),
                        ibuMax = number("ibu_max"),
                        ebcMin = number("ebc_min"),
                        ebcMax = number("ebc_max"),
                    )
                },
            profile =
                style.norbryggChildren("profile").singleOrNull()?.let { profile ->
                    StyleProfileData(
                        aroma = profile.norbryggText("aroma"),
                        look = profile.norbryggText("look"),
                        flavor = profile.norbryggText("flavor"),
                        mouthfeel = profile.norbryggText("mouthfeel"),
                        examples = profile.norbryggText("examples"),
                    )
                },
        )
}

private const val NORBRYGG_NAMESPACE = "https://norbrygg.no/typedefinisjoner"

internal fun Element.norbryggChildren(name: String): List<Element> =
    (0 until childNodes.length)
        .mapNotNull { childNodes.item(it) as? Element }
        .filter { it.namespaceURI == NORBRYGG_NAMESPACE && it.localName == name }

internal fun Element.norbryggText(name: String) =
    norbryggChildren(name)
        .singleOrNull()
        ?.textContent
        ?.trim()
        ?.takeIf(String::isNotEmpty)

internal fun Element.norbryggRequiredText(name: String) = requireNotNull(norbryggText(name))
