package io.github.glacier_jellyfin.androidtv.core.data.geodata

import java.util.Locale

/** Which place pack language a UI language tag stands for. */
internal object PackLanguage {

    /** The code for Chinese that is not Simplified; no pack has it, so the lookups fall back to English. */
    const val CHINESE_OTHER = "zh-Hant"

    private val TRADITIONAL_REGIONS = setOf("TW", "HK", "MO")

    /**
     * The ISO 639-1 code of a language tag (`pt-BR`, `pt_BR`, `zh-Hans-CN`), lower case. Chinese in Simplified script
     * gives `zh`, any other Chinese (Traditional, or Taiwan, Hong Kong and Macao without a script) gives
     * [CHINESE_OTHER], because the `zh` names of the packs are Simplified. An unreadable tag gives an empty string.
     */
    fun of(tag: String): String {
        val locale = Locale.forLanguageTag(tag.replace('_', '-'))
        val language = locale.language
        return if (language == "zh" && !isSimplifiedChinese(locale)) CHINESE_OTHER else language
    }

    /**
     * Chinese in Simplified script: the script is Hans, or there is no script and the region is not Taiwan, Hong Kong
     * or Macao. The same test as `ReleaseNotes.candidates` in core:updater, which does not depend on this module.
     */
    fun isSimplifiedChinese(locale: Locale): Boolean = locale.language == "zh" &&
        if (locale.script.isEmpty()) locale.country !in TRADITIONAL_REGIONS else locale.script == "Hans"
}
