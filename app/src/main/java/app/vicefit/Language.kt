package app.vicefit

import java.util.Locale

/** App languages. The name is always shown in its own language, so it can be found without reading the current one. */
enum class Language(val code: String, val nativeName: String, val locale: Locale) {
    PT("pt", "Português", Locale.forLanguageTag("pt-BR")),
    EN("en", "English", Locale.US),
    ES("es", "Español", Locale.forLanguageTag("es")),
}

/** A UI text in all three languages. Becomes a String in the current language. */
class Localized(val pt: String, val en: String, val es: String) {
    fun get(language: Language): String = when (language) {
        Language.PT -> pt
        Language.EN -> en
        Language.ES -> es
    }

    val text: String get() = get(I18n.current)

    override fun toString(): String = text

    fun all(): List<String> = listOf(pt, en, es)
}

/** Creates a localized text (fixed order: pt, en, es). */
fun t(pt: String, en: String, es: String) = Localized(pt, en, es)

/** Text in the current language (fixed order: pt, en, es). */
fun tr(pt: String, en: String, es: String): String = Localized(pt, en, es).text

object I18n {
    /** Saved value when the language follows the system. */
    const val AUTO = "auto"

    /** Language in use. The Activity sets it on start and recreates the screen when it changes. */
    @Volatile
    var current: Language = Language.EN

    /** System language: Portuguese and Spanish from any country; everything else falls back to English. */
    fun fromSystem(locale: Locale): Language = when (locale.language) {
        "pt" -> Language.PT
        "es" -> Language.ES
        else -> Language.EN
    }

    /** [choice] is what is saved: "auto" (or nothing) follows the system, otherwise a language code. */
    fun resolve(choice: String?, system: Locale): Language =
        Language.entries.firstOrNull { it.code == choice } ?: fromSystem(system)

    /** Next menu option: Automatic → Português → English → Español → Automatic. */
    fun next(choice: String?): String {
        val options = listOf(AUTO) + Language.entries.map { it.code }
        val i = options.indexOf(choice ?: AUTO).coerceAtLeast(0)

        return options[(i + 1) % options.size]
    }

    /** Menu label of the option. Automatic shows which language it picked; short, so it fits next to the row name. */
    fun label(choice: String?, system: Locale): String {
        val language = Language.entries.firstOrNull { it.code == choice }
        if (language != null) {
            return language.nativeName
        }

        return "Auto (" + fromSystem(system).nativeName + ")"
    }
}
