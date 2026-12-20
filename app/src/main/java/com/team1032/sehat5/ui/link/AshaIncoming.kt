package com.team1032.sehat5.ui.link

import android.net.Uri
import androidx.compose.runtime.Composable
import com.team1032.sehat5.AppContainer

/** ASHA phone: an update file from an elder's phone adds or refreshes that person on her list. */
@Composable
fun AshaIncoming(c: AppContainer, uri: Uri?, onHandled: () -> Unit) {
    // TODO(ASHA agent): import the file (code asked once per elder), keep the ASHA's own visit checks.
    ElderPhoneIncoming(uri, onHandled)
}
