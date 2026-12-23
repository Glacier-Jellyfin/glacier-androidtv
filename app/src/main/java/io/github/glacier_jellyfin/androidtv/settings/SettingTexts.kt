package io.github.glacier_jellyfin.androidtv.settings

import io.github.glacier_jellyfin.androidtv.core.data.media.Languages
import io.github.glacier_jellyfin.androidtv.core.data.settings.Language

/** Languages of Glacier itself, each named in its own language. */
internal val UiLanguages = listOf(
    Language("de", "Deutsch"),
    Language("en", "English"),
    Language("es", "Español"),
    Language("fr", "Français"),
    Language("hu", "Magyar"),
    Language("it", "Italiano"),
    Language("nl", "Nederlands"),
    Language("pl", "Polski"),
    Language("pt-BR", "Português (Brasil)"),
    Language("pt-PT", "Português (Portugal)"),
    Language("ro", "Română"),
    Language("zh-CN", "简体中文"),
)

/** A language code as the server keeps it, named in the device language. */
internal fun languageName(state: SettingsUiState, code: String): String =
    state.languages.firstOrNull { it.code.equals(code, ignoreCase = true) }?.name
        ?: Languages.name(code)
        ?: code
