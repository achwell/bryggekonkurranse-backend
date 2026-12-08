package no.bryggerkonkurranse.configuration

import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.IllformedLocaleException
import java.util.Locale

@Component
class Messages {
    private val mapper = JsonMapper.builder().build()
    private val catalogs =
        listOf("nb", "en").associateWith { language ->
            ClassPathResource("i18n/$language.json").inputStream.use { mapper.readTree(it) }
        }
    private val texts =
        catalogs.mapValues { (language, catalog) ->
            val result = mutableMapOf<String, String>()

            fun collect(node: JsonNode) {
                require(node.isObject) { "Invalid translation group in $language" }
                node.properties().forEach { (key, value) ->
                    if (value.isObject) {
                        collect(value)
                    } else {
                        require(value.isString) { "Invalid translation: $language.$key" }
                        require(result.put(key, value.asString()) == null) { "Duplicate translation: $language.$key" }
                    }
                }
            }
            collect(catalog)
            result
        }

    fun catalog(language: String): JsonNode {
        val locale =
            try {
                Locale.Builder().setLanguageTag(language.replace('_', '-')).build()
            } catch (_: IllformedLocaleException) {
                Locale.ROOT
            }
        return catalogs.getValue(catalogLanguage(locale))
    }

    private fun catalogLanguage(locale: Locale): String = if (locale.language == "en") "en" else "nb"

    fun text(
        locale: Locale,
        key: String,
        values: Map<String, String> = emptyMap(),
    ): String {
        val language = catalogLanguage(locale)
        val message =
            texts.getValue(language)[key]
                ?: error("Missing translation: $language.$key")
        return Regex("\\{(\\w+)}").replace(message) { match ->
            values[match.groupValues[1]] ?: error("Missing translation parameter: $key.${match.groupValues[1]}")
        }
    }
}
