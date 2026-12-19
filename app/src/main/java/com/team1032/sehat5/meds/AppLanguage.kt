package com.team1032.sehat5.meds

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Reminders run without an Activity, and before Android 13 only Activities get the app's own language,
 * so a Hindi user with an English phone got English reminders. [language] is the app's choice ("hi" / "en").
 */
fun Context.inAppLanguage(language: String): Context =
    createConfigurationContext(Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) })
