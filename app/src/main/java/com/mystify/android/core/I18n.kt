package com.mystify.android.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class AppLanguage(val code: String, val label: String, val rtl: Boolean = false)

/**
 * Loads Mystify's 13 transferred JSON translation catalogs from `assets/i18n/<lang>.json`
 * with English fallback and `{placeholder}` formatting.
 */
object I18n {
    val LANGUAGES: List<AppLanguage> = listOf(
        AppLanguage("en", "English"),
        AppLanguage("ar", "العربية", rtl = true),
        AppLanguage("de", "Deutsch"),
        AppLanguage("es", "Español"),
        AppLanguage("fr", "Français"),
        AppLanguage("hi", "हिन्दी"),
        AppLanguage("id", "Bahasa Indonesia"),
        AppLanguage("it", "Italiano"),
        AppLanguage("ja", "日本語"),
        AppLanguage("pl", "Polski"),
        AppLanguage("pt", "Português"),
        AppLanguage("ru", "Русский"),
        AppLanguage("tr", "Türkçe"),
        AppLanguage("zh", "中文"),
    )

    private val _language = MutableStateFlow(LANGUAGES.first())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    @Volatile
    private var table: Map<String, String> = emptyMap()

    fun setLanguage(context: Context, code: String) {
        val chosen = LANGUAGES.find { it.code == code } ?: LANGUAGES.first()
        table = if (chosen.code == "en") {
            emptyMap()
        } else {
            runCatching {
                val raw = context.assets.open("i18n/${chosen.code}.json").bufferedReader().use { it.readText() }
                Json.parseToJsonElement(raw).jsonObject.mapValues { (_, v) -> v.jsonPrimitive.content }
            }.getOrDefault(emptyMap())
        }
        _language.value = chosen
    }

    fun tr(english: String): String = table[english]?.takeIf { it.isNotBlank() } ?: english

    fun tf(template: String, vararg args: Pair<String, String>): String {
        var out = tr(template)
        for ((k, v) in args) {
            out = out.replace("{$k}", v)
        }
        return out
    }
}
