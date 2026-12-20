package com.team1032.sehat5.ui.link

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.team1032.sehat5.AppContainer
import android.util.Log
import com.team1032.sehat5.R
import com.team1032.sehat5.TAG
import com.team1032.sehat5.core.data.ImportResult
import com.team1032.sehat5.link.LinkCode
import com.team1032.sehat5.link.LinkError
import com.team1032.sehat5.link.LinkFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Opens update files, asks for the code once, imports. Never throws to the UI.
 * [single] = true: a family-member phone that follows one elder. false: an ASHA phone, where every elder who
 * sends from their phone joins her list (nobody is dropped) and her own visit checks stay (see LinkMerge).
 */
class ViewerViewModel(private val c: AppContainer, private val single: Boolean = true) : ViewModel() {
    private val _pending = MutableStateFlow<ByteArray?>(null)
    val pending: StateFlow<ByteArray?> = _pending
    private val _message = MutableStateFlow<Int?>(null)
    /** String resource id of the line to show, or null. */
    val message: StateFlow<Int?> = _message
    private val _imports = MutableStateFlow(0)
    /** Bumped after every successful import, so the home screen reloads its dates. */
    val imports: StateFlow<Int> = _imports

    fun onFilePicked(bytes: ByteArray?, onNeedCode: () -> Unit, onImported: (Long) -> Unit) {
        _message.value = null
        if (bytes == null) { _message.value = R.string.viewer_failed; return } // unreadable or too big
        if (LinkFile.peekLinkId(bytes) == null) { _message.value = R.string.viewer_not_update; return }
        viewModelScope.launch {
            val key = runCatching { c.health.incomingKeyFor(bytes) }.getOrNull()
            if (key != null) import(bytes, key, onImported)
            else { _pending.value = bytes; onNeedCode() }
        }
    }

    fun onCode(text: String, onImported: (Long) -> Unit) {
        _message.value = null
        val bytes = _pending.value ?: run { _message.value = R.string.viewer_failed; return }  // the app was closed in between: pick the file again
        val key = LinkCode.parse(text)
        if (key == null) { _message.value = R.string.viewer_bad_code; return }
        viewModelScope.launch { import(bytes, key, onImported) }
    }

    fun onConnect(text: String, onConnected: (Long) -> Unit) {
        _message.value = null
        val key = LinkCode.parse(text)
        if (key == null) { _message.value = R.string.viewer_bad_code; return }
        viewModelScope.launch {
            try {
                val id = c.health.connectIncoming(key, System.currentTimeMillis(), single)
                // An ASHA keeps checking whoever is active; a blank "waiting" person never becomes active.
                if (single) c.settings.update { it.copy(activePersonId = id) }
                onConnected(id)
            } catch (e: Exception) { Log.w(TAG, "link: connect failed", e); _message.value = R.string.viewer_connect_failed }
        }
    }

    private val _sheet = MutableStateFlow<Pair<Long, String>?>(null)
    /** (personId, "en"/"hi") after an update the elder sent to show the doctor sheet; cleared by [sheetOpened]. */
    val sheet: StateFlow<Pair<Long, String>?> = _sheet

    fun sheetOpened() { _sheet.value = null }

    fun clearMessage() { _message.value = null }

    private suspend fun import(bytes: ByteArray, key: ByteArray, onImported: (Long) -> Unit) {
        try {
            when (val r = c.health.importUpdate(bytes, key, System.currentTimeMillis(), single)) {
                is ImportResult.Imported -> {
                    _pending.value = null
                    c.settings.update { it.copy(activePersonId = r.personId) }
                    _imports.value++ // home re-reads "update received" / "last check"
                    _message.value = R.string.viewer_imported
                    r.sheetLang?.let { _sheet.value = r.personId to it }
                    onImported(r.personId)
                }
                ImportResult.AlreadyHave -> { _pending.value = null; _message.value = R.string.viewer_already }
                is ImportResult.Paused -> { _pending.value = null; _message.value = R.string.asha_import_paused }
            }
        } catch (e: LinkError.WrongCode) {
            _message.value = R.string.viewer_wrong_code
        } catch (e: LinkError.NotAnUpdate) {
            _message.value = R.string.viewer_not_update
        } catch (e: Exception) {
            _message.value = R.string.viewer_failed
        }
    }
}
