package com.team1032.sehat5.sos

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.team1032.sehat5.TAG
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import kotlin.coroutines.resume

/** Real texts and calls. Never logs a name, number or message. */
class SosSender(private val context: Context) : SosPhone {
    override val telephony get() = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    override val canSms get() = granted(Manifest.permission.SEND_SMS)
    override val canCall get() = granted(Manifest.permission.CALL_PHONE)

    override val airplaneMode get() = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0

    /** Two SIMs set to "ask every time": a text sent by the app may not go out. */
    val noDefaultSim get() = telephony && SubscriptionManager.getDefaultSmsSubscriptionId() == SubscriptionManager.INVALID_SUBSCRIPTION_ID

    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")  // SosPlan.actions checks canSms first; a refusal lands in the catch
    override suspend fun sms(phone: String, text: String): Boolean = suspendCancellableCoroutine { cont ->
        val action = "${context.packageName}.SOS_SENT.${UUID.randomUUID()}"
        var left = 0
        var ok = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (resultCode != Activity.RESULT_OK) { ok = false; Log.w(TAG, "sos: sms part failed ($resultCode)") }
                if (--left == 0) { unregister(this); if (cont.isActive) cont.resume(ok) }
            }
        }
        cont.invokeOnCancellation { unregister(receiver) }
        try {
            val sms = manager()
            val parts = sms.divideMessage(text)
            left = parts.size
            ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
            val sent = ArrayList(parts.indices.map { n ->
                PendingIntent.getBroadcast(context, n, Intent(action).setPackage(context.packageName), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT)
            })
            sms.sendMultipartTextMessage(phone, null, parts, sent, null)
        } catch (e: Exception) {
            Log.w(TAG, "sos: sms not sent (${e.javaClass.simpleName})")
            unregister(receiver)
            if (cont.isActive) cont.resume(false)
        }
    }

    private fun unregister(r: BroadcastReceiver) { runCatching { context.unregisterReceiver(r) } }

    @Suppress("DEPRECATION")
    private fun manager(): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(SmsManager::class.java) else SmsManager.getDefault()

    private val telecom get() = context.getSystemService(TelecomManager::class.java)

    /**
     * Straight to Android's phone service, not ACTION_CALL: with a second calling app installed, that intent
     * stops on an "open with" chooser and nobody is called until it is answered (OnePlus 9 Pro, 20 Dec).
     */
    @SuppressLint("MissingPermission")  // SosPlan.actions checks canCall first; a refusal lands in the catch
    override fun call(phone: String): Boolean = try {
        telecom.placeCall(tel(phone), Bundle().apply { putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true) }); true
    } catch (e: Exception) {
        Log.w(TAG, "sos: call not started (${e.javaClass.simpleName})"); false
    }

    override fun dial(phone: String) = openIn(telecom?.defaultDialerPackage, Intent(Intent.ACTION_DIAL, tel(phone)))

    /** The SMS app with the number and text filled in; the person presses send. */
    fun openSms(phone: String, text: String) =
        openIn(Telephony.Sms.getDefaultSmsPackage(context), Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).putExtra("sms_body", text))

    private fun tel(phone: String) = Uri.fromParts("tel", phone, null)

    /** The phone's default app, so no chooser appears; any app that can if that one won't open. */
    private fun openIn(pkg: String?, i: Intent) = (pkg != null && open(Intent(i).setPackage(pkg))) || open(i)

    private fun open(i: Intent): Boolean = try {
        context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) {
        Log.w(TAG, "sos: could not open ${i.action} (${e.javaClass.simpleName})"); false
    }
}
