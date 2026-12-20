package com.team1032.sehat5.sos

import android.content.Context
import com.team1032.sehat5.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The SOS text: first name, time, what to do. No health data and no location. */
object SosMessage {
    /** [context] must already be in the app's language (see `inAppLanguage`). */
    fun compose(context: Context, personName: String, at: Long): String =
        build(context.getString(R.string.sos_message), personName, at, context.resources.configuration.locales[0])

    fun build(template: String, personName: String, at: Long, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String {
        val time = DateTimeFormatter.ofPattern("d MMM, h:mm a", locale).format(Instant.ofEpochMilli(at).atZone(zone))
        return String.format(locale, template, personName.trim().substringBefore(' '), time)
    }
}
