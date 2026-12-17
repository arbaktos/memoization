package com.example.android.memoization.ui.features.language

import com.example.android.memoization.ui.features.addnewpair.keyboardLocaleTag
import java.text.Collator
import java.util.Locale

/**
 * One language in the picker, whatever the number of codes the translation api has for it:
 * Serbian is one row with its Latin and Cyrillic codes, English one row with its regions.
 */
data class LanguageGroup(
    /** The ISO language, "sr"; the code itself for one the system cannot read. */
    val key: String,
    /** In the learner's language: "Serbian". */
    val name: String,
    /** In the language itself: "Srpski"; null when it is the same as [name] or unknown. */
    val selfName: String?,
    /** The api's English name, matched by the search as well. */
    val englishNames: List<String>,
    val variants: List<LanguageVariant>,
) {
    val scripts: List<LanguageVariant> get() = variants.distinctBy { it.script }

    /** The regions offered for [script], in the order the api lists them. */
    fun regions(script: String): List<LanguageVariant> = variants.filter { it.script == script }

    fun variant(code: String?): LanguageVariant? = variants.firstOrNull { it.code == code }
}

/** One of the api's codes for a language: "sr-Latn_RS" is Serbian, Latin, Serbia. */
data class LanguageVariant(
    val code: String,
    /** ISO 15924, "Latn"; empty when the code names none. */
    val script: String,
    val scriptName: String?,
    /** ISO 3166, "RS"; empty when the code names none. */
    val region: String,
    val regionName: String?,
)

object LanguageChoice {

    /** The api's codes, one group per language, by name in the learner's language. */
    fun groups(codes: List<Pair<String, String>>, inLocale: Locale = Locale.getDefault()): List<LanguageGroup> {
        val byKey = LinkedHashMap<String, MutableList<Pair<String, String>>>()
        codes.forEach { (code, english) -> byKey.getOrPut(keyOf(code)) { mutableListOf() } += code to english }
        val collator = Collator.getInstance(inLocale)
        return byKey.map { (key, items) ->
            val locale = Locale.forLanguageTag(key)
            val named = key.length in 2..3 && locale.getDisplayLanguage(inLocale).let { it.isNotBlank() && !it.equals(key, true) }
            val name = if (named) locale.getDisplayLanguage(inLocale).capitalized(inLocale) else items.first().second
            val selfName = if (named) locale.getDisplayLanguage(locale).capitalized(locale).takeUnless { it.equals(name, true) || it.equals(key, true) } else null
            LanguageGroup(
                key = key,
                name = name,
                selfName = selfName,
                englishNames = items.map { it.second },
                variants = items.map { (code, _) -> variantOf(code, inLocale) },
            )
        }.sortedWith(compareBy(collator) { it.name })
    }

    fun keyOf(code: String): String =
        keyboardLocaleTag(code)?.let { Locale.forLanguageTag(it).language }?.takeIf { it.isNotEmpty() } ?: code

    private fun variantOf(code: String, inLocale: Locale): LanguageVariant {
        val locale = keyboardLocaleTag(code)?.let { Locale.forLanguageTag(it) }
        val script = locale?.script.orEmpty()
        val region = locale?.country.orEmpty()
        return LanguageVariant(
            code = code,
            script = script,
            scriptName = script.takeIf { it.isNotEmpty() }?.let { locale!!.getDisplayScript(inLocale).capitalized(inLocale) },
            region = region,
            regionName = region.takeIf { it.isNotEmpty() }?.let { locale!!.getDisplayCountry(inLocale) },
        )
    }

    /** Matches either name, the name in the language itself, or the api's English one. */
    fun search(groups: List<LanguageGroup>, query: String): List<LanguageGroup> {
        val q = query.trim()
        if (q.isEmpty()) return groups
        return groups.filter { group ->
            group.name.contains(q, true) || group.selfName?.contains(q, true) == true ||
                group.englishNames.any { it.contains(q, true) }
        }
    }

    /** The groups of [codes] (the latest picked first) that are still offered. */
    fun recent(groups: List<LanguageGroup>, codes: List<String>, limit: Int = MAX_RECENT): List<Pair<LanguageGroup, LanguageVariant>> =
        codes.mapNotNull { code -> groups.firstOrNull { it.variant(code) != null }?.let { it to it.variant(code)!! } }
            .distinctBy { it.first.key }
            .take(limit)

    const val MAX_RECENT = 3

    private fun String.capitalized(locale: Locale) = replaceFirstChar { it.titlecase(locale) }
}

/** A keyboard layout the learner has enabled in the system, as one row of the picker. */
data class KeyboardLayout(
    /** Unique among the rows: the input method and its subtype. */
    val id: String,
    /** The language the layout types, "sr-Latn"; a field hints its keyboard with it. */
    val tag: String,
    /** "Serbian (Latin)". */
    val name: String,
    /** The keyboard app: "Gboard". */
    val app: String,
)

object KeyboardChoice {

    /**
     * Every layout, those that type [code] first - the closest first: same script, then same
     * region. A layout naming no script stands for its language's usual one.
     */
    fun ranked(layouts: List<KeyboardLayout>, code: String): List<KeyboardLayout> {
        val target = keyboardLocaleTag(code)?.let { Locale.forLanguageTag(it) } ?: return layouts
        return layouts.withIndex()
            .sortedWith(compareByDescending<IndexedValue<KeyboardLayout>> { score(it.value, target) }.thenBy { it.index })
            .map { it.value }
    }

    /** The layouts that type [code] at all, in the order of [ranked]. */
    fun matching(layouts: List<KeyboardLayout>, code: String): List<KeyboardLayout> {
        val target = keyboardLocaleTag(code)?.let { Locale.forLanguageTag(it) } ?: return emptyList()
        return ranked(layouts, code).filter { score(it, target) > 0 }
    }

    /** 0 for another language or script; more the closer the layout is. */
    private fun score(layout: KeyboardLayout, target: Locale): Int {
        val locale = Locale.forLanguageTag(layout.tag)
        if (locale.language != target.language || target.language.isEmpty()) return 0
        val wanted = target.script.ifEmpty { USUAL_SCRIPT[target.language].orEmpty() }
        val has = locale.script.ifEmpty { USUAL_SCRIPT[locale.language].orEmpty() }
        if (wanted.isNotEmpty() && has.isNotEmpty() && wanted != has) return 0
        var score = 1
        if (locale.script.isNotEmpty() && locale.script == target.script) score += 2
        if (locale.country.isNotEmpty() && locale.country == target.country) score += 1
        return score
    }

    /**
     * What a side stores for the layout picked: null for the one the side's language brings up
     * anyway, so a later change of language takes its own keyboard along.
     */
    fun stored(layouts: List<KeyboardLayout>, code: String, picked: KeyboardLayout?): String? =
        picked?.takeUnless { it == matching(layouts, code).firstOrNull() }?.tag

    /** The row a side's stored [tag] stands for: that layout, else the closest to its language. */
    fun selected(layouts: List<KeyboardLayout>, code: String, tag: String?): KeyboardLayout? =
        tag?.let { t -> layouts.firstOrNull { it.tag == t } } ?: matching(layouts, code).firstOrNull()

    /** Scripts a language is written in when its code does not say. */
    private val USUAL_SCRIPT = mapOf(
        "sr" to "Cyrl", "zh" to "Hans", "uz" to "Latn", "az" to "Latn", "bs" to "Latn",
        "mn" to "Cyrl", "pa" to "Guru", "kk" to "Cyrl", "ru" to "Cyrl", "uk" to "Cyrl",
        "be" to "Cyrl", "bg" to "Cyrl", "mk" to "Cyrl", "en" to "Latn", "de" to "Latn",
        "es" to "Latn", "fr" to "Latn", "it" to "Latn", "pt" to "Latn", "hr" to "Latn",
    )
}
