package com.team1032.sehat5.ui.guide

/** A button the helper can point at. The screen that owns the button marks it with `Modifier.guideTarget`. */
enum class GuideTarget { START_CHECK, STRIP_DATE, REMINDER_TIMES, DOCTOR_SHEET }

/**
 * What the helper can take a person to. It only opens screens and points: the person presses the real
 * button. Nothing here starts a check, deletes, withdraws or gives medicine advice.
 * [route] is null for the family call, which opens the phone's dialler.
 */
enum class GuideIntent(val route: String?, val target: GuideTarget? = null) {
    CHECK("home", GuideTarget.START_CHECK),
    MEDICINES("meds"),
    RESULTS("results"),
    CALL_FAMILY(null),
    STRIP_DATE("meds", GuideTarget.STRIP_DATE),
    REMINDER_TIMES("meds", GuideTarget.REMINDER_TIMES),
    DOCTOR_SHEET("results", GuideTarget.DOCTOR_SHEET),
    SETTINGS("settings"),
    PEOPLE("people"),
    REFERRALS("referrals"),
}

/** The popup's two pages. Voice accepts anything on either page. */
data class GuideChoices(val first: List<GuideIntent>, val more: List<GuideIntent>) {
    val all: List<GuideIntent> get() = first + more
}

object Guide {
    /**
     * The only screens that show the helper. A list of allowed screens, not of hidden ones, so a new screen
     * stays clear until someone decides otherwise. Left out on purpose: the check (it must not disturb a
     * test or sit near STOP), the two camera screens, the medicine reminder and adding a person.
     */
    val SCREENS = setOf("home", "results", "meds", "meds_times", "settings", "your_data", "contact", "people", "referrals", "family_link")

    /** [withdrawn]: after "stop using my data" only the data rights are left, so no helper. */
    fun visibleOn(route: String?, withdrawn: Boolean): Boolean = !withdrawn && route in SCREENS

    fun choices(asha: Boolean, hasContact: Boolean): GuideChoices {
        val more = listOf(GuideIntent.STRIP_DATE, GuideIntent.REMINDER_TIMES, GuideIntent.DOCTOR_SHEET, GuideIntent.SETTINGS)
        return if (asha) {
            GuideChoices(listOf(GuideIntent.CHECK, GuideIntent.PEOPLE, GuideIntent.RESULTS, GuideIntent.REFERRALS), more)
        } else {
            // No saved contact: no call button that leads nowhere.
            GuideChoices(listOfNotNull(GuideIntent.CHECK, GuideIntent.MEDICINES, GuideIntent.RESULTS, GuideIntent.CALL_FAMILY.takeIf { hasContact }), more)
        }
    }
}
