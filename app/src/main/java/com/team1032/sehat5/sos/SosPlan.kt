package com.team1032.sehat5.sos

import com.team1032.sehat5.core.data.AppSettings
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.core.data.db.PersonEntity
import com.team1032.sehat5.core.model.Mode

/** Who SOS reaches. [phone] is already cleaned by [SosPlan.cleanNumber]. */
data class SosContact(val name: String, val phone: String)

/** Whether the SOS button is shown: not at all, as "set up SOS", or ready to use. */
enum class SosStatus { HIDDEN, OFF, ON }

/** How SOS calls the first contact: by itself, by opening the dialer with the number filled in, or (demo) not at all. */
enum class CallWay { AUTO, DIALER, NONE }

/** What SOS does on this phone right now. [sms] false = the result screen offers the SMS app instead. */
data class SosActions(val sms: Boolean, val call: CallWay)

/** SOS decisions with no Android in them, so every case is unit-tested. */
object SosPlan {
    const val COUNTDOWN_S = 5
    const val MAX_CONTACTS = 2
    /** Contact role for SOS numbers. Separate from "family" and "asha": they were given for a different purpose. */
    const val ROLE = "sos"

    /** Digits with an optional leading +, or null if it can't be a full phone number. Hindi digits become 0-9. */
    fun cleanNumber(raw: String): String? {
        val digits = raw.mapNotNull { it.digitToIntOrNull() }.joinToString("")
        if (digits.length !in 10..15) return null
        return if (raw.trim().startsWith("+")) "+$digits" else digits
    }

    /** Valid numbers in order, each person once (+91 98… and 098… are the same phone), at most [MAX_CONTACTS]. */
    fun contacts(all: List<SosContact>): List<SosContact> = all
        .mapNotNull { c -> cleanNumber(c.phone)?.let { SosContact(c.name.trim(), it) } }
        .distinctBy { it.phone.takeLast(10) }
        .take(MAX_CONTACTS)

    /** The SOS contacts saved for a person. The demo person has no SOS setup, so their family contact stands in. */
    fun saved(person: PersonEntity, rows: List<ContactEntity>): List<SosContact> =
        contacts(rows.filter { it.role == ROLE || (person.isDemo && it.role == "family") }.map { SosContact(it.name, it.phone) })

    /** A demo person never texts or calls anyone, whatever the phone allows (COMPLIANCE §4). */
    fun actions(demo: Boolean, telephony: Boolean, canSms: Boolean, canCall: Boolean): SosActions = when {
        demo -> SosActions(sms = false, call = CallWay.NONE)
        !telephony -> SosActions(sms = false, call = CallWay.DIALER)
        else -> SosActions(sms = canSms, call = if (canCall) CallWay.AUTO else CallWay.DIALER)
    }

    /** Family mode on the elder's own phone, for the person who agreed to it. The demo person always has it, as a dry run. */
    fun status(s: AppSettings, p: PersonEntity): SosStatus = when {
        s.viewer || s.mode == Mode.ASHA || p.withdrawnAt != null -> SosStatus.HIDDEN
        p.isDemo || s.sosPersonId == p.id -> SosStatus.ON
        else -> SosStatus.OFF
    }
}
