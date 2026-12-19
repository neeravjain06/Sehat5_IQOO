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
    /**
     * [medsReview]: 5+ medicines a day (adds the medicine-review line). [medicines]: names to show the doctor (referrals only).
     */
    fun compose(personName: String, decision: AlertDecision, asha: Boolean, isDemo: Boolean = false, medsReview: Boolean = false, medicines: List<String> = emptyList()): String {
        val r = context.resources
        val first = personName.trim().substringBefore(' ')
        // A referral fires on one WHO flag (PRD §6), so it must not claim "for more than a week".
        val changes = decision.capacities.distinct().map { r.getString(if (asha) flagRes(it) else changeRes(it)) }
        val lines = buildList {
            if (isDemo) add(r.getString(R.string.alert_demo_label))
            add(r.getString(if (asha) R.string.alert_head_asha else R.string.alert_head_family, first))
            changes.forEach { add("• $it") }
            add(r.getString(if (asha) R.string.alert_next_asha else R.string.alert_next_family, first))
            if (medsReview) add(r.getString(R.string.meds_review))
            if (asha && medicines.isNotEmpty()) add(r.getString(R.string.alert_meds_list, medicines.joinToString(", ")))
            add(r.getString(R.string.alert_footer))
        }
        return lines.joinToString("\n")
    }

    fun shareIntent(text: String): Intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text),
        null,
    )

    private fun flagRes(c: Capacity) = when (c) {
        Capacity.MOBILITY -> R.string.referral_flag_mobility
        Capacity.COGNITION -> R.string.referral_flag_cognition
        Capacity.HEARING -> R.string.referral_flag_hearing
        Capacity.VISION -> R.string.referral_flag_vision
        Capacity.MOOD -> R.string.referral_flag_mood
        Capacity.VITALITY -> R.string.referral_flag_vitality
    }

    private fun changeRes(c: Capacity) = when (c) {
        Capacity.MOBILITY -> R.string.alert_change_mobility
        Capacity.COGNITION -> R.string.alert_change_cognition
        Capacity.HEARING -> R.string.alert_change_hearing
        Capacity.VISION -> R.string.alert_change_vision
        Capacity.MOOD -> R.string.alert_change_mood
        // Grip joins this line only once GripTest.VALIDATED: until then it can never be the reason for an alert.
        Capacity.VITALITY -> R.string.alert_change_vitality
    }
}
