package com.lampstandhq.introibo.storage.settings

import com.lampstandhq.introibo.data.content.ContentStore

/**
 * User-facing settings enums and key constants.
 * Ported from iOS Introibo/Storage/Settings.swift.
 *
 * All keys live under the "settings.*" prefix to match the iOS
 * UserDefaults layout.
 */

// ---------------------------------------------------------------------------
// Missal rite
// ---------------------------------------------------------------------------

enum class MissalRite(val rawValue: String, private val labelEN: String, val short: String) {
    RITE_1962("1962", "1962 Missal (Roncalli)", "Missále Romanum 1962"),
    RITE_1955("1955", "1955 Holy Week reforms", "Missále Romanum 1955"),
    PRE_1955("pre1955", "Pre-1955 rubrics", "Missále Romanum pre-1955");

    /** Vernacular display label. */
    val label: String get() = ContentStore.uiString("settings.rite.$rawValue", labelEN)

    companion object {
        fun fromRaw(raw: String?): MissalRite =
            entries.firstOrNull { it.rawValue == raw } ?: RITE_1962
    }
}

// ---------------------------------------------------------------------------
// Office form
// ---------------------------------------------------------------------------

/**
 * Which Breviary the Divine Office follows. ROMAN assembles the hours under
 * the Missal rite chosen above; MONASTIC_1963 shows the Breviarium
 * Monasticum (1963) as Divinum Officium prints it (office_monastic*.json,
 * MonasticOffice), for the dates that table covers.
 * iOS mirror: Introibo/Storage/Settings.swift
 */
enum class OfficeForm(val rawValue: String, private val labelEN: String) {
    ROMAN("roman", "Roman Breviary (follows the Missal rite)"),
    MONASTIC_1963("monastic1963", "Monastic Breviary (1963)");

    /** Vernacular display label. */
    val label: String get() = ContentStore.uiString("settings.office.$rawValue", labelEN)

    companion object {
        fun fromRaw(raw: String?): OfficeForm =
            entries.firstOrNull { it.rawValue == raw } ?: ROMAN
    }
}

// ---------------------------------------------------------------------------
// Penance discipline
// ---------------------------------------------------------------------------

enum class PenanceDiscipline(val rawValue: String, private val labelEN: String, val short: String) {
    DISCIPLINE_1962("1962", "1962 discipline", "Codex 1962"),
    DISCIPLINE_1917("1917", "1917 Code", "Codex 1917"),
    STRICT("strict", "Stricter (pre-Pius XII)", "Discipline stricta");

    /** Vernacular display label. */
    val label: String get() = ContentStore.uiString("settings.penance.$rawValue", labelEN)

    companion object {
        fun fromRaw(raw: String?): PenanceDiscipline =
            entries.firstOrNull { it.rawValue == raw } ?: DISCIPLINE_1962
    }
}

// ---------------------------------------------------------------------------
// Font range
// ---------------------------------------------------------------------------

enum class FontRange(
    val rawValue: String,
    private val labelEN: String,
    val min: Float,
    val max: Float,
    val defaultVal: Float,
) {
    SMALLER("smaller", "Smaller", 0.7f, 1.1f, 0.85f),
    NORMAL("normal", "Normal", 1.0f, 1.5f, 1.15f),
    BIGGER("bigger", "Bigger", 1.3f, 2.0f, 1.5f);

    /** Vernacular display label. */
    val label: String get() = ContentStore.uiString("settings.font.$rawValue", labelEN)

    companion object {
        fun fromRaw(raw: String?): FontRange =
            entries.firstOrNull { it.rawValue == raw } ?: NORMAL
    }
}

// ---------------------------------------------------------------------------
// Font size scale constants
// ---------------------------------------------------------------------------

object FontSizeScale {
    const val MIN: Float = 0.7f
    const val MAX: Float = 2.0f
    const val DEFAULT_VALUE: Float = 1.15f

    fun coerce(value: Float): Float =
        if (value < MIN || value > MAX) DEFAULT_VALUE else value
}

// ---------------------------------------------------------------------------
// Language mode
// ---------------------------------------------------------------------------

enum class LanguageMode(val rawValue: String) {
    BOTH("both"),
    LATIN_ONLY("latin"),
    VERNACULAR("vernacular");

    /** Display label; the vernacular rows name the chosen vernacular. */
    fun label(vernacular: VernacularLanguage = VernacularLanguage.ENGLISH): String = when (this) {
        BOTH -> ContentStore.uiString("settings.language.both", "Latin & {0}").replace("{0}", vernacular.displayName)
        LATIN_ONLY -> ContentStore.uiString("settings.language.latin", "Latin Only")
        VERNACULAR -> ContentStore.uiString("settings.language.vernacular", "{0} Only").replace("{0}", vernacular.displayName)
    }

    companion object {
        fun fromRaw(raw: String?): LanguageMode =
            entries.firstOrNull { it.rawValue == raw } ?: BOTH
    }
}

// ---------------------------------------------------------------------------
// Vernacular language
// ---------------------------------------------------------------------------

/**
 * Which vernacular the eng-side of every bilingual surface shows. A
 * language's coverage is its *_<code>.json overlays (prayers_es.json,
 * prayers_fr.json…); anything not covered falls back to English.
 *
 * [released] is false while a language is still being filled in: it is
 * offered only in debug builds, never in a store build.
 */
enum class VernacularLanguage(val rawValue: String, val displayName: String, val released: Boolean = true) {
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français");

    companion object {
        /** The languages the pickers offer. */
        val selectable: List<VernacularLanguage>
            get() = entries.filter { it.released || com.lampstandhq.introibo.BuildConfig.DEBUG }

        fun fromRaw(raw: String?): VernacularLanguage =
            selectable.firstOrNull { it.rawValue == raw } ?: ENGLISH
    }
}

// ---------------------------------------------------------------------------
// App theme
// ---------------------------------------------------------------------------

enum class AppTheme(val rawValue: String, private val labelEN: String, val latin: String) {
    PARCHMENT("parchment", "Parchment", "Membrana"),
    WHITE("white", "Clean White", "Candida"),
    DARK("dark", "Dark (Walnut)", "Obscura");

    /** Vernacular display label. */
    val label: String get() = ContentStore.uiString("settings.theme.$rawValue", labelEN)

    companion object {
        fun fromRaw(raw: String?): AppTheme =
            entries.firstOrNull { it.rawValue == raw } ?: PARCHMENT
    }
}

// ---------------------------------------------------------------------------
// Settings keys — typed constants so views can't misspell them
// ---------------------------------------------------------------------------

object SettingsKey {
    const val RITE = "settings.rite"
    const val PENANCE = "settings.penance"
    const val DARK_MODE = "settings.darkMode"
    const val THEME = "settings.theme"
    const val LANGUAGE = "settings.language"
    const val FONT_SIZE = "settings.fontSize"
    const val FONT_RANGE = "settings.fontRange"
    const val TEXT_DARKNESS = "settings.textDarkness"
    const val SHOW_LEONINE_PRAYERS = "settings.showLeoninePrayers"
    const val SHOW_UPCOMING_FEASTS = "settings.showUpcomingFeasts"
    /** The quote on the Home screen (DailyQuote.Choice), and the reader's own. */
    const val HOME_QUOTE = "settings.homeQuote"
    const val HOME_QUOTE_OWN = "settings.homeQuoteOwn"
    /** Read the Martyrology in the second part of Prime (on by default). */
    const val PRIME_MARTYROLOGY = "settings.primeMartyrology"
    const val VERNACULAR_LANG = "settings.vernacularLang"
    /** Roman or Monastic Breviary for the Divine Office. */
    const val OFFICE_FORM = "settings.officeForm"
}
