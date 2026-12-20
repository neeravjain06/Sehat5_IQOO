package com.team1032.sehat5.ui.link

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.IntentCompat
import com.team1032.sehat5.R

/** The file in an "Open with" (VIEW) or "Share to Sehat5" (SEND) intent, or null for any other launch. */
fun updateUri(i: Intent): Uri? = when (i.action) {
    Intent.ACTION_VIEW -> i.data
    Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)
    else -> null
}

/** An elder's own phone (Family mode) never imports updates: it says where the file belongs and drops it. */
@Composable
fun ElderPhoneIncoming(uri: Uri?, onHandled: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(uri) {
        if (uri == null) return@LaunchedEffect
        Toast.makeText(ctx, R.string.link_open_elsewhere, Toast.LENGTH_LONG).show()
        onHandled()
    }
}
