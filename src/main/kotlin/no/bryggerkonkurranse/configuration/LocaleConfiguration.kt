package no.bryggerkonkurranse.configuration

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.LocaleResolver
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver
import java.time.Clock
import java.time.ZoneId
import java.util.Locale

@Configuration
class LocaleConfiguration {
    @Bean
    fun applicationClock(): Clock = Clock.system(ZoneId.of("Europe/Oslo"))

    @Bean
    fun localeResolver(): LocaleResolver =
        AcceptHeaderLocaleResolver().apply {
            supportedLocales = listOf(Locale.forLanguageTag("nb"), Locale.ENGLISH)
            setDefaultLocale(Locale.forLanguageTag("nb"))
        }
}
