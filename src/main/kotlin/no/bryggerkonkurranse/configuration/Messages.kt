package no.bryggerkonkurranse.configuration

import org.springframework.core.io.ClassPathResource
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.util.Locale

@Component
class Messages {
    private val mapper = JsonMapper.builder().build()
    private val catalogs = listOf("nb", "en").associateWith { language ->
        ClassPathResource("i18n/$language.json").inputStream.use { mapper.readTree(it) }
    }

    fun text(locale: Locale, key: String, values: Map<String, String> = emptyMap()): String {
        val language = if (locale.language == "en") "en" else "nb"
        val message = catalogs.getValue(language).get(key)
            ?: error("Missing translation: $language.$key")
        require(message.isTextual) { "Invalid translation: $language.$key" }
        return Regex("\\{(\\w+)}").replace(message.asString()) { match ->
            values[match.groupValues[1]] ?: error("Missing translation parameter: $key.${match.groupValues[1]}")
        }
    }
}
