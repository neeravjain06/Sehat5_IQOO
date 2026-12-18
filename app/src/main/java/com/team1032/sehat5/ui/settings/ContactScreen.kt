package com.team1032.sehat5.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.team1032.sehat5.AppContainer
import com.team1032.sehat5.R
import com.team1032.sehat5.core.data.db.ContactEntity
import com.team1032.sehat5.ui.components.BigButton
import com.team1032.sehat5.ui.components.ElderScreen
import com.team1032.sehat5.ui.components.ElderTextField
import com.team1032.sehat5.ui.components.Para
import kotlinx.coroutines.launch

/** Add, change or remove who alerts go to, after onboarding. Edits only the contact for the current mode. */
@Composable
fun ContactScreen(c: AppContainer, personId: Long, asha: Boolean, onDone: () -> Unit) {
    val role = if (asha) "asha" else "family"
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var others by remember { mutableStateOf<List<ContactEntity>>(emptyList()) }
    var had by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(personId) {
        val all = c.health.contacts(personId)
        all.firstOrNull { it.role == role }?.let { name = it.name; phone = it.phone; had = true }
        others = all.filter { it.role != role }
    }
    val valid = phone.filter { it.isDigit() }.length >= 10
    fun save(keep: Boolean) = scope.launch {
        val mine = if (keep) listOf(ContactEntity(personId = personId, name = name.trim(), phone = phone.trim(), role = role)) else emptyList()
        c.health.setContacts(personId, others + mine)
        onDone()
    }
    val title = stringResource(R.string.ob_contact_title)
    val body = stringResource(if (asha) R.string.ob_contact_body_asha else R.string.ob_contact_body_family)
    ElderScreen(
        title = title,
        speak = "$title. $body",
        onBack = onDone,
        primary = stringResource(R.string.contact_save) to { save(keep = true) },
        primaryEnabled = valid,
        secondary = if (had) stringResource(R.string.contact_remove) to { save(keep = false) } else null,
    ) {
        Para(body)
        ElderTextField(name, { name = it }, stringResource(R.string.ob_contact_name))
        ElderTextField(phone, { v -> phone = v.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(16) }, stringResource(R.string.ob_contact_phone), KeyboardType.Phone)
    }
}
