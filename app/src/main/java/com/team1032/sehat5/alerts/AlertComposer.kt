package com.team1032.sehat5.alerts

import android.content.Context
import android.content.Intent
import com.team1032.sehat5.R
import com.team1032.sehat5.core.model.AlertDecision
import com.team1032.sehat5.core.model.Capacity

/**
 * Writes the family alert or ASHA referral (PRD §6 alert content): first name, what changed in
 * plain words, the next step, and the screening disclaimer. No diagnosis words, no raw numbers.
 * Nothing is sent by the app: the user previews it and picks WhatsApp, SMS or anything else.
 */
class AlertComposer(private val context: Context) {

    /** [isDemo]: demo data is labelled in the message itself too, so a forwarded demo alert never reads as real (COMPLIANCE §4). */
    fun compose(personName: String, decision: AlertDecision, asha: Boolean, isDemo: Boolean = false): String {
        val r = context.resources
        val first = personName.trim().substringBefore(' ')
        val changes = decision.capacities.distinct().map { r.getString(changeRes(it)) }
        val lines = buildList {
            if (isDemo) add(r.getString(R.string.alert_demo_label))
            add(r.getString(if (asha) R.string.alert_head_asha else R.string.alert_head_family, first))
            changes.forEach { add("• $it") }
            add(r.getString(if (asha) R.string.alert_next_asha else R.string.alert_next_family, first))
            add(r.getString(R.string.alert_footer))
        }
        return lines.joinToString("\n")
    }

    fun shareIntent(text: String): Intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
        null,
    )

    private fun changeRes(c: Capacity) = when (c) {
        Capacity.MOBILITY -> R.string.alert_change_mobility
        Capacity.COGNITION -> R.string.alert_change_cognition
        Capacity.HEARING -> R.string.alert_change_hearing
        Capacity.VISION -> R.string.alert_change_vision
        Capacity.MOOD -> R.string.alert_change_mood
        Capacity.VITALITY -> R.string.alert_change_vitality
    }
}
