package com.unbora.app.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.unbora.app.R
import java.util.Locale

/** Idioma do app. No Android 13 ou mais novo quem guarda a escolha é o sistema; antes disso, o próprio app. */
object Languages {
    /** Cada idioma no nome de quem o fala. Mantenha igual a `res/xml/locales.xml`. */
    val ALL = listOf(
        "pt-BR" to "Português", "en" to "English", "es" to "Español", "fr" to "Français", "de" to "Deutsch",
        "it" to "Italiano", "ja" to "日本語", "ko" to "한국어", "zh-CN" to "简体中文", "ar" to "العربية",
    )

    private const val FILE = "idioma"
    private const val KEY = "tag"

    /** Etiqueta escolhida; null quando segue o celular. */
    fun chosen(context: Context): String? {
        val tag = if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.takeIf { !it.isEmpty }?.get(0)?.toLanguageTag()
        } else {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
        } ?: return null
        val language = Locale.forLanguageTag(tag).language
        return ALL.firstOrNull { Locale.forLanguageTag(it.first).language == language }?.first
    }

    /** A tela é refeita no idioma novo; cidade, salvos e a posição na navegação continuam. */
    fun choose(activity: Activity, tag: String?) {
        if (tag == chosen(activity)) return
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
            activity.recreate()
        }
    }

    /**
     * Contexto no idioma certo. Quando o celular usa um idioma sem tradução, os textos caem no inglês;
     * aqui números, plurais e o lado da leitura passam a acompanhar o inglês também.
     */
    fun wrap(base: Context): Context {
        val chosen = if (Build.VERSION.SDK_INT >= 33) base else chosen(base)?.let { base.speaking(it) } ?: base
        val spoken = chosen.getString(R.string.language_tag)
        val current = chosen.resources.configuration.locales[0].language
        return if (Locale.forLanguageTag(spoken).language == current) chosen else chosen.speaking(spoken)
    }

    private fun Context.speaking(tag: String): Context =
        createConfigurationContext(Configuration(resources.configuration).apply { setLocales(LocaleList.forLanguageTags(tag)) })
}
