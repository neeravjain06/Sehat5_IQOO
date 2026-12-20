package com.team1032.sehat5.ui.guide

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.navigation.NavHostController
import com.team1032.sehat5.TAG
import com.team1032.sehat5.core.data.HealthRepo

/** Who "Call my family" rings. */
sealed interface GuideFamily {
    /** No family contact saved: the choice is not shown. */
    data object None : GuideFamily
    /** Demo data: the choice explains itself instead of opening the dialler. */
    data object Demo : GuideFamily
    data class Number(val phone: String) : GuideFamily
}

/** Reads the saved family contact again on every screen change, because it can be edited in Settings. */
@Composable
fun rememberGuideFamily(health: HealthRepo, personId: Long, demo: Boolean, route: String?): State<GuideFamily> =
    produceState<GuideFamily>(if (demo) GuideFamily.Demo else GuideFamily.None, personId, demo, route) {
        val phone = if (demo) null else runCatching { health.contacts(personId) }.getOrDefault(emptyList()).firstOrNull { it.role == "family" && it.phone.isNotBlank() }?.phone
        value = if (demo) GuideFamily.Demo else phone?.let(GuideFamily::Number) ?: GuideFamily.None
    }

/** Opens the phone's dialler with the number filled in. The person presses call: the helper never calls by itself. */
fun dialFamily(ctx: Context, phone: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))) }
        .onFailure { Log.w(TAG, "guide: no dialler", it) }
}

/** Opens [route] with Home underneath, so Back always leads Home however the helper was used. */
fun NavHostController.guideTo(route: String) {
    when {
        currentDestination?.route == route -> Unit
        route == "home" -> popBackStack("home", inclusive = false)
        else -> navigate(route) { popUpTo("home"); launchSingleTop = true }
    }
}
