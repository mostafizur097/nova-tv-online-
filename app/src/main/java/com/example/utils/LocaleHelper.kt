package com.example.utils

import android.content.Context
import android.content.res.Configuration
import com.example.model.AppLanguage
import java.util.Locale

object LocaleHelper {
    fun wrapContext(base: Context, language: AppLanguage): Context {
        val locale = Locale.forLanguageTag(language.code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
