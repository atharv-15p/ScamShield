
package com.theunstoppables.scamshield.ui.screens

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.widget.Toast

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.core.content.ContextCompat

import com.theunstoppables.scamshield.SmsAlertEvent
import com.theunstoppables.scamshield.SmsAlertStore
import com.theunstoppables.scamshield.SmsSentReceiver

import com.theunstoppables.scamshield.data.local.ScamShieldDatabase
import com.theunstoppables.scamshield.data.local.ScanHistoryEntity
import com.theunstoppables.scamshield.data.repository.ScanHistoryRepository

import kotlinx.coroutines.launch

import org.json.JSONArray
import org.json.JSONObject

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// --------------------------------------------------
// TRUSTED CONTACT MODEL
// --------------------------------------------------

private data class TrustedContact(
    val name: String,
    val phone: String
)

// --------------------------------------------------
// TRUSTED CONTACT STORAGE
// --------------------------------------------------

private object TrustedContactStore {

    private const val PREFS_NAME = "scamshield_family_preferences"
    private const val CONTACTS_KEY = "trusted_contacts"

    fun load(context: Context): List<TrustedContact> {

        return try {
            val raw = context.getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            ).getString(CONTACTS_KEY, "[]") ?: "[]"

            val array = JSONArray(raw)
            val contacts = mutableListOf<TrustedContact>()

            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)

                contacts.add(
                    TrustedContact(
                        name = item.getString("name"),
                        phone = item.getString("phone")
                    )
                )
            }

            contacts

        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(
        context: Context,
        contacts: List<TrustedContact>
    ) {

        val array = JSONArray()

        contacts.forEach { contact ->

            array.put(
                JSONObject().apply {
                    put("name", contact.name)
                    put("phone", contact.phone)
                }
            )
        }

        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).edit()
            .putString(CONTACTS_KEY, array.toString())
            .apply()
    }
}

// --------------------------------------------------
// EMERGENCY SMS FUNCTION
// --------------------------------------------------

private fun sendEmergencySms(
    context: Context,
    contact: TrustedContact
) {

    val eventId = System.currentTimeMillis()

    val sentIntent = Intent(
        SmsSentReceiver.ACTION_SMS_SENT
    ).apply {

        setPackage(context.packageName)

        putExtra(
            SmsSentReceiver.EXTRA_EVENT_ID,
            eventId
        )

        putExtra(
            SmsSentReceiver.EXTRA_CONTACT_NAME,
            contact.name
        )

        putExtra(
            SmsSentReceiver.EXTRA_PHONE,
            contact.phone
        )
    }

    val pendingIntent = PendingIntent.getBroadcast(
        context,
        eventId.hashCode(),
        sentIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
    )

    val message =
        "SCAMSHIELD EMERGENCY ALERT: I may need assistance. Please contact me as soon as possible."

    try {

        val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }

        smsManager.sendTextMessage(
            contact.phone,
            null,
            message,
            pendingIntent,
            null
        )

        Toast.makeText(
            context,
            "Emergency SMS sending requested.",
            Toast.LENGTH_SHORT
        ).show()

    } catch (e: Exception) {

        Toast.makeText(
            context,
            "Unable to send SMS: ${e.message}",
            Toast.LENGTH_LONG
        ).show()
    }
}

// --------------------------------------------------
// BASIC PLACEHOLDER SCREEN
// --------------------------------------------------

@Composable
fun BasicScreen(
    icon: String,
    title: String,
    description: String
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            icon,
            fontSize = 42.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            description,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// --------------------------------------------------
// FAMILY SAFETY SCREEN
// --------------------------------------------------

@Composable
fun FamilyScreen() {

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var contacts by remember {
        mutableStateOf(TrustedContactStore.load(context))
    }

    var contactName by remember {
        mutableStateOf("")
    }

    var contactPhone by remember {
        mutableStateOf("")
    }

    var selectedContact by remember {
        mutableStateOf<TrustedContact?>(null)
    }

    var showSendConfirmation by remember {
        mutableStateOf(false)
    }

    var showDeleteConfirmation by remember {
        mutableStateOf<TrustedContact?>(null)
    }

    var smsPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val smsPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            smsPermissionGranted = granted

            if (granted && selectedContact != null) {
                showSendConfirmation = true
            } else if (!granted) {

                Toast.makeText(
                    context,
                    "SMS permission is required to send emergency alerts.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    fun refreshContacts() {
        contacts = TrustedContactStore.load(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Text(
            "FAMILY SAFETY",
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Text(
            "Trusted Contacts",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Add people you trust and contact them through emergency SMS alerts.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // ADD CONTACT CARD

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp)
        ) {

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    "ADD TRUSTED CONTACT",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Contact name") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = {
                        contactPhone = it.filter { character ->
                            character.isDigit() ||
                                    character == '+' ||
                                    character == ' ' ||
                                    character == '-'
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Phone number") },
                    singleLine = true
                )

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {

                        val cleanPhone = contactPhone
                            .replace(" ", "")
                            .replace("-", "")

                        if (contactName.isBlank()) {

                            Toast.makeText(
                                context,
                                "Enter a contact name.",
                                Toast.LENGTH_SHORT
                            ).show()

                        } else if (
                            cleanPhone.count { it.isDigit() } < 10 ||
                            cleanPhone.count { it.isDigit() } > 15
                        ) {

                            Toast.makeText(
                                context,
                                "Enter a valid phone number.",
                                Toast.LENGTH_SHORT
                            ).show()

                        } else if (
                            contacts.any {
                                it.phone == cleanPhone
                            }
                        ) {

                            Toast.makeText(
                                context,
                                "This contact already exists.",
                                Toast.LENGTH_SHORT
                            ).show()

                        } else {

                            val updated = contacts + TrustedContact(
                                name = contactName.trim(),
                                phone = cleanPhone
                            )

                            TrustedContactStore.save(
                                context,
                                updated
                            )

                            contacts = updated
                            contactName = ""
                            contactPhone = ""

                            Toast.makeText(
                                context,
                                "Trusted contact added.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text("ADD CONTACT")
                }
            }
        }

        // CONTACT LIST

        Text(
            "YOUR TRUSTED CONTACTS",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        if (contacts.isEmpty()) {

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {

                Text(
                    "No trusted contacts added yet.",
                    modifier = Modifier.padding(18.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

        } else {

            contacts.forEach { contact ->

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {

                        Text(
                            contact.name,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            contact.phone,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {

                            Button(
                                modifier = Modifier.weight(1f),
                                onClick = {

                                    selectedContact = contact

                                    if (smsPermissionGranted) {
                                        showSendConfirmation = true
                                    } else {
                                        smsPermissionLauncher.launch(
                                            Manifest.permission.SEND_SMS
                                        )
                                    }
                                }
                            ) {
                                Text("SEND ALERT")
                            }

                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    showDeleteConfirmation = contact
                                }
                            ) {
                                Text("DELETE")
                            }
                        }
                    }
                }
            }
        }

        // SMS PERMISSION STATUS

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                Text(
                    "SMS PERMISSION",
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    if (smsPermissionGranted) {
                        "Permission granted. Emergency SMS can be requested."
                    } else {
                        "Permission has not been granted. Android will request it when you send an alert."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Text(
            "SMS sending depends on your SIM, mobile network and operator. A successful sending callback does not guarantee delivery to the recipient.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    // SEND CONFIRMATION

    if (showSendConfirmation && selectedContact != null) {

        AlertDialog(
            onDismissRequest = {
                showSendConfirmation = false
            },
            title = {
                Text("Send Emergency Alert?")
            },
            text = {
                Text(
                    "Send an emergency SMS to ${selectedContact!!.name} (${selectedContact!!.phone})?"
                )
            },
            confirmButton = {

                TextButton(
                    onClick = {

                        val contact = selectedContact!!

                        showSendConfirmation = false

                        if (smsPermissionGranted) {
                            sendEmergencySms(context, contact)
                        }

                        selectedContact = null
                    }
                ) {
                    Text("SEND")
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {
                        showSendConfirmation = false
                        selectedContact = null
                    }
                ) {
                    Text("CANCEL")
                }
            }
        )
    }

    // DELETE CONFIRMATION

    if (showDeleteConfirmation != null) {

        AlertDialog(
            onDismissRequest = {
                showDeleteConfirmation = null
            },
            title = {
                Text("Delete Contact?")
            },
            text = {
                Text(
                    "Remove ${showDeleteConfirmation!!.name} from trusted contacts?"
                )
            },
            confirmButton = {

                TextButton(
                    onClick = {

                        val updated = contacts.filterNot {
                            it.phone == showDeleteConfirmation!!.phone
                        }

                        TrustedContactStore.save(
                            context,
                            updated
                        )

                        contacts = updated
                        showDeleteConfirmation = null
                    }
                ) {
                    Text("DELETE")
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {
                        showDeleteConfirmation = null
                    }
                ) {
                    Text("CANCEL")
                }
            }
        )
    }
}

// --------------------------------------------------
// ALERTS SCREEN
// --------------------------------------------------

@Composable
fun AlertsScreen() {

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val repository = remember {
        ScanHistoryRepository(
            ScamShieldDatabase.getDatabase(context).scanHistoryDao()
        )
    }

    val scans by repository
        .getAllScans()
        .collectAsState(initial = emptyList())

    var smsEvents by remember {
        mutableStateOf(SmsAlertStore.load(context))
    }

    var showClearScanConfirmation by remember {
        mutableStateOf(false)
    }

    var showClearSmsConfirmation by remember {
        mutableStateOf(false)
    }

    // Listen for SMS result updates.

    DisposableEffect(context) {

        val receiver = object : BroadcastReceiver() {

            override fun onReceive(
                context: Context,
                intent: Intent
            ) {

                if (
                    intent.action ==
                    SmsSentReceiver.ACTION_SMS_RESULT_UPDATED
                ) {
                    smsEvents = SmsAlertStore.load(context)
                }
            }
        }

        val filter = IntentFilter(
            SmsSentReceiver.ACTION_SMS_RESULT_UPDATED
        )

        if (Build.VERSION.SDK_INT >= 33) {

            context.registerReceiver(
                receiver,
                filter,
                Context.RECEIVER_NOT_EXPORTED
            )

        } else {

            @Suppress("DEPRECATION")
            context.registerReceiver(
                receiver,
                filter
            )
        }

        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 24.dp,
                bottom = 30.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            item {

                Text(
                    "SECURITY ALERTS",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    "Detection History",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    "Review previous URL and SMS scans and emergency alert activity.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // SCAN HISTORY HEADER

            item {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        "SCAN HISTORY (${scans.size})",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    if (scans.isNotEmpty()) {

                        TextButton(
                            onClick = {
                                showClearScanConfirmation = true
                            }
                        ) {
                            Text("CLEAR ALL")
                        }
                    }
                }
            }

            if (scans.isEmpty()) {

                item {

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Text(
                            "No scan records available yet.",
                            modifier = Modifier.padding(18.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

            } else {

                items(
                    items = scans,
                    key = { it.id }
                ) { scan ->

                    ScanHistoryCard(
                        scan = scan,
                        onDelete = {

                            coroutineScope.launch {
                                repository.deleteScan(scan.id)
                            }
                        }
                    )
                }
            }

            // SMS ALERT HISTORY HEADER

            item {

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Text(
                        "EMERGENCY SMS HISTORY (${smsEvents.size})",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    if (smsEvents.isNotEmpty()) {

                        TextButton(
                            onClick = {
                                showClearSmsConfirmation = true
                            }
                        ) {
                            Text("CLEAR ALL")
                        }
                    }
                }
            }

            if (smsEvents.isEmpty()) {

                item {

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Text(
                            "No emergency SMS events recorded yet.",
                            modifier = Modifier.padding(18.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

            } else {

                items(
                    items = smsEvents,
                    key = { it.id }
                ) { event ->

                    SmsAlertHistoryCard(
                        event = event,
                        onDelete = {

                            SmsAlertStore.delete(
                                context,
                                event.id
                            )

                            smsEvents = SmsAlertStore.load(context)
                        }
                    )
                }
            }

            item {

                Text(
                    "SMS status represents the Android sending callback. It does not confirm that the recipient received the message.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    // CLEAR SCANS CONFIRMATION

    if (showClearScanConfirmation) {

        AlertDialog(
            onDismissRequest = {
                showClearScanConfirmation = false
            },
            title = {
                Text("Clear Scan History?")
            },
            text = {
                Text("This will permanently delete all URL and SMS scan records.")
            },
            confirmButton = {

                TextButton(
                    onClick = {

                        coroutineScope.launch {
                            repository.clearHistory()
                        }

                        showClearScanConfirmation = false
                    }
                ) {
                    Text("CLEAR")
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {
                        showClearScanConfirmation = false
                    }
                ) {
                    Text("CANCEL")
                }
            }
        )
    }

    // CLEAR SMS EVENTS CONFIRMATION

    if (showClearSmsConfirmation) {

        AlertDialog(
            onDismissRequest = {
                showClearSmsConfirmation = false
            },
            title = {
                Text("Clear SMS Alert History?")
            },
            text = {
                Text("This will permanently delete the recorded emergency SMS events.")
            },
            confirmButton = {

                TextButton(
                    onClick = {

                        SmsAlertStore.clear(context)
                        smsEvents = emptyList()

                        showClearSmsConfirmation = false
                    }
                ) {
                    Text("CLEAR")
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {
                        showClearSmsConfirmation = false
                    }
                ) {
                    Text("CANCEL")
                }
            }
        )
    }
}

// --------------------------------------------------
// SCAN HISTORY CARD
// --------------------------------------------------

@Composable
private fun ScanHistoryCard(
    scan: ScanHistoryEntity,
    onDelete: () -> Unit
) {

    val threatColor = when (scan.threatLevel.uppercase()) {

        "DANGEROUS" -> Color(0xFFFF5252)

        "SUSPICIOUS" -> Color(0xFFFFB74D)

        else -> Color(0xFF43D49B)
    }

    var expanded by remember {
        mutableStateOf(false)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {

        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    scan.threatLevel.uppercase(),
                    color = threatColor,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "${scan.riskScore}/100",
                    color = threatColor,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = scan.url,
                fontWeight = FontWeight.Medium,
                maxLines = if (expanded) Int.MAX_VALUE else 2
            )

            Text(
                formatTimestamp(scan.timestamp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )

            TextButton(
                onClick = {
                    expanded = !expanded
                }
            ) {
                Text(
                    if (expanded) "SHOW LESS" else "VIEW DETAILS"
                )
            }

            if (expanded) {

                HorizontalDivider()

                Text(
                    "WARNINGS",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    scan.warnings.ifBlank {
                        "No warnings recorded."
                    },
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    "RECOMMENDATION",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    scan.recommendation,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onDelete
            ) {
                Text("DELETE RECORD")
            }
        }
    }
}

// --------------------------------------------------
// SMS ALERT HISTORY CARD
// --------------------------------------------------

@Composable
private fun SmsAlertHistoryCard(
    event: SmsAlertEvent,
    onDelete: () -> Unit
) {

    val statusColor = if (event.success) {
        Color(0xFF43D49B)
    } else {
        Color(0xFFFF5252)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                Text(
                    event.contactName,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    if (event.success) "SENT" else "FAILED",
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                event.phone,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                event.detail,
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                formatTimestamp(event.timestamp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onDelete
            ) {
                Text("DELETE RECORD")
            }
        }
    }
}

// --------------------------------------------------
// TIMESTAMP FORMATTER
// --------------------------------------------------

private fun formatTimestamp(timestamp: Long): String {

    return try {

        SimpleDateFormat(
            "dd MMM yyyy • hh:mm a",
            Locale.getDefault()
        ).format(Date(timestamp))

    } catch (e: Exception) {
        "Unknown date"
    }
}

// --------------------------------------------------
// SETTINGS SCREEN
// --------------------------------------------------

@Composable
fun SettingsScreen() {

    val context = LocalContext.current

    val smsPermissionGranted = remember {

        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SEND_SMS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 24.dp,
            bottom = 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        item {

            Text(
                "SCAMSHIELD",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                "Settings",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                "Manage your security preferences and learn more about your protection.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }

        // OVERVIEW

        item {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {

                Column(
                    modifier = Modifier.padding(18.dp)
                ) {

                    Text(
                        "⚙️  SETTINGS OVERVIEW",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "Your ScamShield control centre",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(7.dp))

                    Text(
                        "Review protection information, emergency alert permissions, privacy practices and application details.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }

        // SECTION 1

        item {

            SettingsSectionTitle(
                "01",
                "PROTECTION PREFERENCES"
            )

            SettingsInfoCard(
                "🛡️",
                "Protection Status",
                "Your protection status can be managed using the protection control on the Home dashboard."
            )

            SettingsInfoCard(
                "🔗",
                "URL Scanning",
                "ScamShield analyses submitted URLs using local detection rules and external URLhaus threat intelligence when the backend is available."
            )

            SettingsInfoCard(
                "💬",
                "SMS Scanning",
                "You can manually paste a suspicious SMS into the scanner. Detection currently uses rule-based analysis."
            )

            SettingsInfoCard(
                "ℹ️",
                "Protection Limitation",
                "The current protection control does not provide continuous background monitoring, automatic website blocking or automatic SMS inbox scanning."
            )
        }

        // SECTION 2

        item {

            SettingsSectionTitle(
                "02",
                "ALERT SETTINGS"
            )

            SettingsInfoCard(
                "📱",
                "SMS Permission",
                if (smsPermissionGranted.value) {
                    "SMS permission is currently granted. ScamShield can request to send emergency messages from your SIM."
                } else {
                    "SMS permission has not been granted. Permission is requested when you choose to send an emergency alert."
                },
                status = if (smsPermissionGranted.value) {
                    "PERMISSION GRANTED"
                } else {
                    "PERMISSION NOT GRANTED"
                },
                statusColor = if (smsPermissionGranted.value) {
                    Color(0xFF43D49B)
                } else {
                    Color(0xFFFFB74D)
                }
            )

            SettingsInfoCard(
                "👨‍👩‍👧",
                "Trusted Contacts",
                "Manage your trusted contacts from the Family Safety section. Contact details are saved locally on your device."
            )

            SettingsInfoCard(
                "📨",
                "Emergency SMS",
                "Emergency messages are sent directly through your SIM after confirmation. Your mobile operator may charge for SMS."
            )

            SettingsInfoCard(
                "📋",
                "SMS Delivery Information",
                "The application records Android's SMS sending result. A successful sending callback does not guarantee that the recipient received the message."
            )
        }

        // SECTION 3

        item {

            SettingsSectionTitle(
                "03",
                "PRIVACY & SECURITY"
            )

            SettingsInfoCard(
                "💾",
                "Local Scan History",
                "URL and SMS scan records are stored locally using the Room database on your device. You can review or delete records from Security Alerts."
            )

            SettingsInfoCard(
                "🔐",
                "Trusted Contact Storage",
                "Trusted contact details and emergency SMS event records are stored locally using Android SharedPreferences."
            )

            SettingsInfoCard(
                "🌐",
                "External URL Analysis",
                "Submitted URLs may be sent to the configured ScamShield backend, which queries URLhaus for known malicious URL intelligence. Avoid submitting private or confidential links."
            )

            SettingsInfoCard(
                "🔒",
                "Data Handling",
                "ScamShield does not currently provide account-based cloud synchronisation. Local data remains subject to your device's security and application storage settings."
            )
        }

        // SECTION 4

        item {

            SettingsSectionTitle(
                "04",
                "APP INFORMATION"
            )

            SettingsInfoCard(
                "📱",
                "Application",
                "ScamShield\nDigital Fraud Detection and Awareness"
            )

            SettingsInfoCard(
                "👥",
                "Development Team",
                "THE UNSTOPPABLES"
            )

            SettingsInfoCard(
                "💻",
                "Technology Stack",
                "Android • Kotlin • Jetpack Compose • Room Database • FastAPI • URLhaus Threat Intelligence"
            )

            SettingsInfoCard(
                "🧠",
                "Detection Technology",
                "Local rule-based URL and SMS analysis combined with external URLhaus intelligence for URL checks."
            )
        }

        // SECTION 5

        item {

            SettingsSectionTitle(
                "05",
                "ABOUT SCAMSHIELD"
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {

                Column(
                    modifier = Modifier.padding(19.dp)
                ) {

                    Text(
                        "🛡️",
                        fontSize = 34.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "Stay Alert. Stay Protected.",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        "ScamShield is a cybersecurity application designed to help users identify potential digital fraud and suspicious online activity.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(15.dp))

                    HorizontalDivider()

                    Spacer(modifier = Modifier.height(15.dp))

                    Text(
                        "CURRENT FEATURES",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    listOf(
                        "URL threat analysis",
                        "URLhaus threat intelligence integration",
                        "Manual suspicious SMS analysis",
                        "Risk scoring and threat indicators",
                        "Security scan history and reports",
                        "Trusted contacts and emergency SMS alerts"
                    ).forEach { feature ->

                        Row(
                            modifier = Modifier.padding(vertical = 5.dp),
                            verticalAlignment = Alignment.Top
                        ) {

                            Text(
                                "✓",
                                color = Color(0xFF43D49B),
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.width(9.dp))

                            Text(
                                feature,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(15.dp))

                    HorizontalDivider()

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "ScamShield is a fraud-awareness and detection assistance tool. Its results should not be treated as a guarantee that a website or message is safe.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // FOOTER

        item {

            Spacer(modifier = Modifier.height(5.dp))

            HorizontalDivider()

            Spacer(modifier = Modifier.height(15.dp))

            Text(
                "SCAMSHIELD • THE UNSTOPPABLES",
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                "Built to promote safer digital experiences.",
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

// --------------------------------------------------
// SETTINGS REUSABLE COMPONENTS
// --------------------------------------------------

@Composable
private fun SettingsSectionTitle(
    number: String,
    title: String
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 5.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            number,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            title,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun SettingsInfoCard(
    icon: String,
    title: String,
    description: String,
    status: String? = null,
    statusColor: Color = MaterialTheme.colorScheme.primary
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 9.dp),
        shape = RoundedCornerShape(15.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalAlignment = Alignment.Top
        ) {

            Text(
                icon,
                fontSize = 23.sp
            )

            Spacer(modifier = Modifier.width(13.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    description,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )

                if (status != null) {

                    Spacer(modifier = Modifier.height(9.dp))

                    Text(
                        status,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
    }
}
