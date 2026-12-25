package com.nessunafiore.meisplayer.core.i18n

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

enum class Language(val code: String, val nativeName: String) {
    ES("es", "Español"), EN("en", "English"), PT("pt", "Português"), IT("it", "Italiano");

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code }

        /** Idioma del sistema si es uno de los cuatro; si no, español. */
        fun system(): Language = fromCode(Locale.getDefault().language) ?: ES

        /** Contexto con el idioma elegido, para attachBaseContext. */
        fun wrap(base: Context, language: Language): Context {
            val config = Configuration(base.resources.configuration)
            val locale = Locale(language.code)
            Locale.setDefault(locale)
            config.setLocale(locale)
            return base.createConfigurationContext(config)
        }
    }
}
