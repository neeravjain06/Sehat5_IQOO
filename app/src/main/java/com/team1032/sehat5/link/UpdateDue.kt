package com.team1032.sehat5.link

/**
 * Elder phone: are there results the family member's phone has not been sent yet?
 * True only with an outgoing link and a check that is newer than the last update sent (or nothing sent yet).
 */
fun updateUnsent(lastCheckAt: Long?, lastSentAt: Long?, linked: Boolean): Boolean = when {
    !linked || lastCheckAt == null -> false
    lastSentAt == null -> true
    else -> lastCheckAt > lastSentAt
}
