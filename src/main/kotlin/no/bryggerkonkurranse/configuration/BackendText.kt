package no.bryggerkonkurranse.configuration

import org.springframework.context.i18n.LocaleContextHolder
import java.util.Locale

private val backendMessages by lazy { Messages() }

fun backendText(
    key: String,
    vararg values: Pair<String, String>,
): String = backendMessages.text(LocaleContextHolder.getLocaleContext()?.locale ?: Locale.forLanguageTag("nb"), key, values.toMap())
