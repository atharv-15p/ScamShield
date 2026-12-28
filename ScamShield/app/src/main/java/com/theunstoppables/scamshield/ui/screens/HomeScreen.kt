package com.theunstoppables.scamshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.theunstoppables.scamshield.data.local.ScamShieldDatabase
import com.theunstoppables.scamshield.data.repository.ScanHistoryRepository
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Green = Color(0xFF43D49B)
private val WarningOrange = Color(0xFFFFB74D)
private val DangerRed = Color(0xFFFF5252)

private data class DailyThreatActivity(
    val day: String,
    val total: Int,
    val safe: Int,
    val suspicious: Int,
    val dangerous: Int
)

@Composable
fun HomeScreen(
    protectionActive: Boolean,
    onToggleProtection: () -> Unit,
    onNavigateToFamily: () -> Unit,
    onNavigateToDetection: () -> Unit,
    alertCount: Int = 0
) {
    val context = LocalContext.current

    val repository = remember {
        ScanHistoryRepository(
            ScamShieldDatabase.getDatabase(context).scanHistoryDao()
        )
    }

    val scans by repository.getAllScans()
        .collectAsState(initial = emptyList())

    // CORE STATISTICS

    val totalScans = scans.size

    val safeScans = scans.count { it.threatLevel == "SAFE" }
    val suspiciousScans = scans.count { it.threatLevel == "SUSPICIOUS" }
    val dangerousScans = scans.count { it.threatLevel == "DANGEROUS" }

    val securityAlerts = suspiciousScans + dangerousScans

    val urlScans = scans.count {
        !it.url.startsWith("SMS: ")
    }

    val smsScans = scans.count {
        it.url.startsWith("SMS: ")
    }

    val averageRisk = if (totalScans > 0) {
        scans.sumOf { it.riskScore } / totalScans
    } else {
        0
    }

    val recentScan = scans.firstOrNull()

    val recentThreats = scans
        .filter {
            it.threatLevel == "DANGEROUS" ||
                    it.threatLevel == "SUSPICIOUS"
        }
        .take(3)

    // FREQUENT WARNING INDICATORS

    val frequentWarnings = remember(scans) {
        scans.flatMap { scan ->
            scan.warnings
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(3)
    }

    // SEVEN-DAY ACTIVITY

    val dailyActivity = remember(scans) {
        val calendar = Calendar.getInstance()
        calendar.firstDayOfWeek = Calendar.MONDAY

        val today = Calendar.getInstance()
        today.set(Calendar.HOUR_OF_DAY, 0)
        today.set(Calendar.MINUTE, 0)
        today.set(Calendar.SECOND, 0)
        today.set(Calendar.MILLISECOND, 0)

        val activities = mutableListOf<DailyThreatActivity>()

        for (offset in 6 downTo 0) {
            val dayCalendar = today.clone() as Calendar
            dayCalendar.add(Calendar.DAY_OF_YEAR, -offset)

            val start = dayCalendar.timeInMillis

            val endCalendar = dayCalendar.clone() as Calendar
            endCalendar.add(Calendar.DAY_OF_YEAR, 1)

            val end = endCalendar.timeInMillis

            val dayScans = scans.filter {
                it.timestamp >= start && it.timestamp < end
            }

            val dayLabel = SimpleDateFormat(
                "EEE",
                Locale.getDefault()
            ).format(Date(start))

            activities.add(
                DailyThreatActivity(
                    day = dayLabel,
                    total = dayScans.size,
                    safe = dayScans.count {
                        it.threatLevel == "SAFE"
                    },
                    suspicious = dayScans.count {
                        it.threatLevel == "SUSPICIOUS"
                    },
                    dangerous = dayScans.count {
                        it.threatLevel == "DANGEROUS"
                    }
                )
            )
        }

        activities
    }

    val weeklyTotal = dailyActivity.sumOf { it.total }
    val weeklySafe = dailyActivity.sumOf { it.safe }
    val weeklySuspicious = dailyActivity.sumOf { it.suspicious }
    val weeklyDangerous = dailyActivity.sumOf { it.dangerous }

    val navy = MaterialTheme.colorScheme.background
    val cardColor = MaterialTheme.colorScheme.surface
    val teal = MaterialTheme.colorScheme.primary
    val white = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(navy)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {

        Spacer(modifier = Modifier.height(22.dp))

        // HEADER

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(
                        Color(0xFF153A45),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("⬡", fontSize = 30.sp, color = teal)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "ScamShield",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = white
                )

                Text(
                    "THE UNSTOPPABLES",
                    fontSize = 9.sp,
                    letterSpacing = 2.sp,
                    color = muted
                )
            }

            Text("●", color = Green, fontSize = 13.sp)

            Spacer(modifier = Modifier.width(5.dp))

            Text("SECURE", color = muted, fontSize = 10.sp)
        }

        Spacer(modifier = Modifier.height(30.dp))

        // GREETING

        Text(
            "Your family.",
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold,
            color = white
        )

        Text(
            "Your protection.",
            fontSize = 29.sp,
            fontWeight = FontWeight.Bold,
            color = teal
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            "Stay one step ahead of phone scams.",
            fontSize = 14.sp,
            color = muted
        )

        Spacer(modifier = Modifier.height(25.dp))

        // PROTECTION CARD

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = cardColor
            )
        ) {
            Column(modifier = Modifier.padding(20.dp)) {

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(55.dp)
                            .background(
                                Color(0xFF193C42),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🛡", fontSize = 29.sp)
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Text(
                            if (protectionActive)
                                "Protection Active"
                            else
                                "Protection Inactive",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = white
                        )

                        Text(
                            if (protectionActive)
                                "Protection session enabled"
                            else
                                "Enable protection to get started",
                            fontSize = 12.sp,
                            color = muted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                HorizontalDivider(color = Color(0xFF293B50))

                Spacer(modifier = Modifier.height(18.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "●",
                        color = if (protectionActive) Green else muted
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        if (protectionActive)
                            "Protection session running"
                        else
                            "Waiting for activation",
                        fontSize = 12.sp,
                        color = muted
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = onToggleProtection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (protectionActive)
                            Color(0xFF33465A)
                        else teal,
                        contentColor = if (protectionActive)
                            white
                        else MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        if (protectionActive)
                            "STOP PROTECTION"
                        else
                            "START PROTECTION",
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onNavigateToDetection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("OPEN LIVE DETECTION")
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    "URL and SMS scanning are available through Detection.",
                    fontSize = 10.sp,
                    color = muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // SECURITY OVERVIEW

        SectionHeading("Security Overview")

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OverviewCard(
                modifier = Modifier.weight(1f),
                icon = "🔍",
                value = totalScans.toString(),
                label = "Total scans"
            )

            OverviewCard(
                modifier = Modifier.weight(1f),
                icon = "⚠",
                value = securityAlerts.toString(),
                label = "Threat alerts"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OverviewCard(
                modifier = Modifier.weight(1f),
                icon = "📊",
                value = "$averageRisk/100",
                label = "Average risk"
            )

            OverviewCard(
                modifier = Modifier.weight(1f),
                icon = "🛡",
                value = "$safeScans",
                label = "Safe scans"
            )
        }

        Spacer(modifier = Modifier.height(27.dp))

        // SCAN TYPE ANALYTICS

        SectionHeading("Scan Analytics")

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OverviewCard(
                modifier = Modifier.weight(1f),
                icon = "🌐",
                value = urlScans.toString(),
                label = "URL scans"
            )

            OverviewCard(
                modifier = Modifier.weight(1f),
                icon = "✉",
                value = smsScans.toString(),
                label = "SMS scans"
            )
        }

        Spacer(modifier = Modifier.height(27.dp))

        // SEVEN-DAY THREAT ACTIVITY TIMELINE

        SectionHeading("7-Day Threat Activity")

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            "Daily scanning activity and threat trends",
            fontSize = 12.sp,
            color = muted
        )

        Spacer(modifier = Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = cardColor
            )
        ) {
            Column(
                modifier = Modifier.padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            weeklyTotal.toString(),
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            color = teal
                        )

                        Text(
                            "Scans in last 7 days",
                            fontSize = 11.sp,
                            color = muted
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "$weeklyDangerous dangerous",
                            fontSize = 11.sp,
                            color = DangerRed
                        )

                        Text(
                            "$weeklySuspicious suspicious",
                            fontSize = 11.sp,
                            color = WarningOrange
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF293B50))

                val maxDailyScans = dailyActivity
                    .maxOfOrNull { it.total }
                    ?.coerceAtLeast(1) ?: 1

                dailyActivity.forEach { day ->

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                day.day,
                                color = white,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )

                            Text(
                                "${day.total} scans",
                                color = muted,
                                fontSize = 11.sp
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(13.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(8.dp)
                                )
                        ) {
                            if (day.total > 0) {
                                val safeWeight =
                                    day.safe.toFloat() / maxDailyScans

                                val suspiciousWeight =
                                    day.suspicious.toFloat() / maxDailyScans

                                val dangerousWeight =
                                    day.dangerous.toFloat() / maxDailyScans

                                if (day.safe > 0) {
                                    Box(
                                        modifier = Modifier
                                            .weight(safeWeight)
                                            .fillMaxHeight()
                                            .background(Green)
                                    )
                                }

                                if (day.suspicious > 0) {
                                    Box(
                                        modifier = Modifier
                                            .weight(suspiciousWeight)
                                            .fillMaxHeight()
                                            .background(WarningOrange)
                                    )
                                }

                                if (day.dangerous > 0) {
                                    Box(
                                        modifier = Modifier
                                            .weight(dangerousWeight)
                                            .fillMaxHeight()
                                            .background(DangerRed)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF293B50))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TimelineLegend("Safe", Green)
                    TimelineLegend("Suspicious", WarningOrange)
                    TimelineLegend("Dangerous", DangerRed)
                }

                Text(
                    "Safe: $weeklySafe  •  Suspicious: $weeklySuspicious  •  Dangerous: $weeklyDangerous",
                    fontSize = 10.sp,
                    color = muted
                )

                if (weeklyTotal == 0) {
                    Text(
                        "No scans recorded in the last 7 days. Your activity will appear here after scanning.",
                        fontSize = 11.sp,
                        color = muted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(27.dp))

        // THREAT DISTRIBUTION

        SectionHeading("Threat Distribution")

        Spacer(modifier = Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = cardColor
            )
        ) {
            Column(
                modifier = Modifier.padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(17.dp)
            ) {
                ThreatBar(
                    label = "Safe",
                    count = safeScans,
                    total = totalScans,
                    color = Green
                )

                ThreatBar(
                    label = "Suspicious",
                    count = suspiciousScans,
                    total = totalScans,
                    color = WarningOrange
                )

                ThreatBar(
                    label = "Dangerous",
                    count = dangerousScans,
                    total = totalScans,
                    color = DangerRed
                )

                HorizontalDivider(color = Color(0xFF293B50))

                Text(
                    "Distribution calculated from ${totalScans} saved scans.",
                    fontSize = 11.sp,
                    color = muted
                )
            }
        }

        Spacer(modifier = Modifier.height(27.dp))

        // FREQUENT INDICATORS

        SectionHeading("Frequently Detected Indicators")

        Spacer(modifier = Modifier.height(14.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = cardColor
            )
        ) {
            Column(
                modifier = Modifier.padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (frequentWarnings.isEmpty()) {
                    Text(
                        "No threat indicators recorded yet.",
                        color = muted,
                        fontSize = 12.sp
                    )
                } else {
                    frequentWarnings.forEachIndexed { index, entry ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                "${index + 1}.",
                                color = teal,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.width(9.dp))

                            Text(
                                entry.key,
                                modifier = Modifier.weight(1f),
                                color = white,
                                fontSize = 12.sp
                            )

                            Text(
                                "${entry.value}x",
                                color = WarningOrange,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(27.dp))

        // FAMILY SAFETY

        SectionHeading("Family Safety")

        Spacer(modifier = Modifier.height(13.dp))

        Card(
            onClick = onNavigateToFamily,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = cardColor
            )
        ) {
            Row(
                modifier = Modifier.padding(17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("👨‍👩‍👧", fontSize = 29.sp)

                Spacer(modifier = Modifier.width(13.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Trusted Contacts",
                        fontWeight = FontWeight.Bold,
                        color = white
                    )

                    Text(
                        "Manage your family members",
                        fontSize = 11.sp,
                        color = muted
                    )
                }

                Text("›", fontSize = 27.sp, color = teal)
            }
        }

        Spacer(modifier = Modifier.height(27.dp))

        // RECENT ACTIVITY

        SectionHeading("Recent Activity")

        Spacer(modifier = Modifier.height(13.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = cardColor
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (recentScan == null) {
                    Text("✓", fontSize = 24.sp, color = Green)

                    Spacer(modifier = Modifier.width(13.dp))

                    Column {
                        Text(
                            "No scans yet",
                            fontWeight = FontWeight.SemiBold,
                            color = white
                        )

                        Text(
                            "Your scan activity will appear here.",
                            fontSize = 11.sp,
                            color = muted
                        )
                    }
                } else {
                    val activityColor = when (recentScan.threatLevel) {
                        "DANGEROUS" -> DangerRed
                        "SUSPICIOUS" -> WarningOrange
                        else -> Green
                    }

                    Text(
                        "●",
                        fontSize = 20.sp,
                        color = activityColor
                    )

                    Spacer(modifier = Modifier.width(13.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Latest scan: ${recentScan.threatLevel}",
                            fontWeight = FontWeight.SemiBold,
                            color = white
                        )

                        Text(
                            recentScan.url,
                            fontSize = 11.sp,
                            color = muted,
                            maxLines = 2
                        )

                        Text(
                            "Risk score: ${recentScan.riskScore}/100",
                            fontSize = 11.sp,
                            color = muted
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(15.dp))

        // RECENT THREATS

        if (recentThreats.isNotEmpty()) {
            SectionHeading("Recent Threat Alerts")

            Spacer(modifier = Modifier.height(13.dp))

            recentThreats.forEach { scan ->
                val threatColor = when (scan.threatLevel) {
                    "DANGEROUS" -> DangerRed
                    else -> WarningOrange
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 9.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = cardColor
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                scan.threatLevel,
                                color = threatColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )

                            Text(
                                "Risk: ${scan.riskScore}/100",
                                color = muted,
                                fontSize = 11.sp
                            )
                        }

                        Text(
                            scan.url,
                            color = white,
                            fontSize = 12.sp,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(25.dp))

        // FOOTER

        Text(
            "SCAMSHIELD • THE UNSTOPPABLES",
            fontSize = 10.sp,
            color = muted,
            letterSpacing = 1.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun TimelineLegend(
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )

        Text(
            label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        title,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
private fun ThreatBar(
    label: String,
    count: Int,
    total: Int,
    color: Color
) {
    val fraction = if (total > 0) {
        count.toFloat() / total.toFloat()
    } else {
        0f
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            )

            Text(
                "$count (${(fraction * 100).toInt()}%)",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }

        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun OverviewCard(
    modifier: Modifier = Modifier,
    icon: String,
    value: String,
    label: String
) {
    val teal = MaterialTheme.colorScheme.primary
    val white = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(icon, fontSize = 21.sp)

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = teal
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                label,
                fontSize = 11.sp,
                color = muted
            )
        }
    }
}
