package com.theunstoppables.scamshield

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import org.json.JSONArray
import org.json.JSONObject

data class SmsAlertEvent(
    val id: Long,
    val contactName: String,
    val phone: String,
    val success: Boolean,
    val detail: String,
    val timestamp: Long
)

object SmsAlertStore {

    private const val PREFS_NAME = "scamshield_family_preferences"
    private const val EVENTS_KEY = "sms_alert_events"
    private const val MAX_EVENTS = 100

    fun load(context: Context): List<SmsAlertEvent> {
        val raw = context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(EVENTS_KEY, "[]") ?: "[]"

        return try {
            val array = JSONArray(raw)
            val events = mutableListOf<SmsAlertEvent>()

            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)

                events.add(
                    SmsAlertEvent(
                        id = item.getLong("id"),
                        contactName = item.getString("contactName"),
                        phone = item.getString("phone"),
                        success = item.getBoolean("success"),
                        detail = item.optString("detail", ""),
                        timestamp = item.getLong("timestamp")
                    )
                )
            }

            events.sortedByDescending { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveResult(
        context: Context,
        id: Long,
        contactName: String,
        phone: String,
        success: Boolean,
        detail: String
    ) {
        val updated = load(context)
            .filterNot { it.id == id }
            .toMutableList()

        updated.add(
            0,
            SmsAlertEvent(
                id = id,
                contactName = contactName,
                phone = phone,
                success = success,
                detail = detail,
                timestamp = System.currentTimeMillis()
            )
        )

        val array = JSONArray()

        updated.take(MAX_EVENTS).forEach { event ->
            array.put(
                JSONObject().apply {
                    put("id", event.id)
                    put("contactName", event.contactName)
                    put("phone", event.phone)
                    put("success", event.success)
                    put("detail", event.detail)
                    put("timestamp", event.timestamp)
                }
            )
        }

        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit()
            .putString(EVENTS_KEY, array.toString())
            .apply()

        val updateIntent = Intent().apply {
            action = SmsSentReceiver.ACTION_SMS_RESULT_UPDATED
            setPackage(context.packageName)
        }

        context.sendBroadcast(updateIntent)
    }

    fun delete(context: Context, id: Long) {
        val remaining = load(context).filterNot { it.id == id }
        writeEvents(context, remaining)
    }

    fun clear(context: Context) {
        writeEvents(context, emptyList())
    }

    private fun writeEvents(
        context: Context,
        events: List<SmsAlertEvent>
    ) {
        val array = JSONArray()

        events.forEach { event ->
            array.put(
                JSONObject().apply {
                    put("id", event.id)
                    put("contactName", event.contactName)
                    put("phone", event.phone)
                    put("success", event.success)
                    put("detail", event.detail)
                    put("timestamp", event.timestamp)
                }
            )
        }

        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit()
            .putString(EVENTS_KEY, array.toString())
            .apply()
    }
}

class SmsSentReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {
        if (intent.action != ACTION_SMS_SENT) return

        val eventId = intent.getLongExtra(
            EXTRA_EVENT_ID,
            -1L
        )

        val contactName = intent.getStringExtra(
            EXTRA_CONTACT_NAME
        ) ?: "Trusted contact"

        val phone = intent.getStringExtra(
            EXTRA_PHONE
        ) ?: "Unknown number"

        if (eventId < 0L) return

        val success = resultCode == Activity.RESULT_OK

        val detail = when (resultCode) {
            Activity.RESULT_OK ->
                "SMS sent successfully."

            SmsManager.RESULT_ERROR_GENERIC_FAILURE ->
                "Generic network or device failure."

            SmsManager.RESULT_ERROR_NO_SERVICE ->
                "No mobile network service."

            SmsManager.RESULT_ERROR_NULL_PDU ->
                "SMS service returned an invalid message."

            SmsManager.RESULT_ERROR_RADIO_OFF ->
                "The phone radio is turned off."

            else ->
                "SMS sending failed (code $resultCode)."
        }

        SmsAlertStore.saveResult(
            context = context.applicationContext,
            id = eventId,
            contactName = contactName,
            phone = phone,
            success = success,
            detail = detail
        )
    }

    companion object {
        const val ACTION_SMS_SENT =
            "com.theunstoppables.scamshield.ACTION_SMS_SENT"

        const val ACTION_SMS_RESULT_UPDATED =
            "com.theunstoppables.scamshield.ACTION_SMS_RESULT_UPDATED"

        const val EXTRA_EVENT_ID =
            "extra_sms_event_id"

        const val EXTRA_CONTACT_NAME =
            "extra_sms_contact_name"

        const val EXTRA_PHONE =
            "extra_sms_phone"
    }
}
