package com.theunstoppables.scamshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theunstoppables.scamshield.detection.UrlAnalyzer
import com.theunstoppables.scamshield.detection.UrlAnalysisResult
import com.theunstoppables.scamshield.detection.ThreatLevel
import com.theunstoppables.scamshield.data.local.ScamShieldDatabase
import com.theunstoppables.scamshield.data.remote.UrlhausApi
import com.theunstoppables.scamshield.data.repository.ScanHistoryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val RiskGreen = Color(0xFF43D49B)
private val RiskAmber = Color(0xFFFFB74D)
private val RiskRed = Color(0xFFFF5252)

@Composable
fun DetectionScreen(
    protectionActive: Boolean,
    onToggleProtection: () -> Unit,
    onBack: () -> Unit,
    onNavigateToSms: () -> Unit
) {
    val teal = MaterialTheme.colorScheme.primary
    val white = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val repository = remember(context) {
        ScanHistoryRepository(
            ScamShieldDatabase.getDatabase(context).scanHistoryDao()
        )
    }

    var urlInput by remember { mutableStateOf("") }
    var analysisResult by remember {
        mutableStateOf<UrlAnalysisResult?>(null)
    }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var intelligenceMessage by remember { mutableStateOf<String?>(null) }
    var isScanning by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Back", color = teal)
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                "SCAMSHIELD",
                color = muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(25.dp))

        Text(
            "THREAT INTELLIGENCE",
            color = teal,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            "Security Scanner",
            color = white,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            "Analyze links and understand the risk indicators behind every result.",
            color = muted,
            fontSize = 13.sp,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(25.dp))

        // URL Scanner
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("01", color = teal, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "URL Security Scanner",
                        color = white,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    "Check a website before opening it.",
                    color = muted,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        analysisResult = null
                        saveMessage = null
                        intelligenceMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("https://example.com")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = teal,
                        unfocusedBorderColor = muted
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        val submittedUrl = urlInput.trim()

                        if (submittedUrl.isNotBlank() && !isScanning) {
                            isScanning = true
                            analysisResult = null
                            saveMessage = null
                            intelligenceMessage =
                                "Checking URLhaus threat intelligence..."

                            coroutineScope.launch {
                                try {
                                    val localResult =
                                        UrlAnalyzer.analyze(submittedUrl)

                                    analysisResult = localResult

                                    var finalResult = localResult

                                    try {
                                        val intelligence =
                                            UrlhausApi.checkUrl(submittedUrl)

                                        if (intelligence.listed) {

                                            val extraWarnings = buildList {
                                                add(
                                                    "Listed in the URLhaus malware database."
                                                )

                                                intelligence.threat?.let {
                                                    add("Threat category: $it")
                                                }

                                                if (intelligence.tags.isNotEmpty()) {
                                                    add(
                                                        "Threat tags: ${
                                                            intelligence.tags.joinToString(", ")
                                                        }"
                                                    )
                                                }
                                            }

                                            finalResult = UrlAnalysisResult(
                                                url = submittedUrl,
                                                threatLevel = ThreatLevel.DANGEROUS,
                                                riskScore = maxOf(
                                                    localResult.riskScore,
                                                    90
                                                ),
                                                warnings = (
                                                        localResult.warnings +
                                                                extraWarnings
                                                        ).distinct(),
                                                recommendation =
                                                "This URL is listed in the URLhaus malware database. Do not open the website or download files from it.",
                                                riskFactors =
                                                localResult.riskFactors
                                            )

                                            intelligenceMessage =
                                                "MALICIOUS URL FOUND — URLhaus has a matching threat record."

                                        } else {
                                            intelligenceMessage =
                                                "URL NOT FOUND — URLhaus returned no matching malware record. This does not guarantee that the URL is safe."
                                        }

                                    } catch (exception: CancellationException) {
                                        throw exception
                                    } catch (_: Exception) {
                                        intelligenceMessage =
                                            "LOOKUP UNAVAILABLE — URLhaus could not be reached. Showing local analysis only."
                                    }

                                    analysisResult = finalResult

                                    try {
                                        repository.saveScan(finalResult)
                                        saveMessage = "✓ Scan saved to history"
                                    } catch (_: Exception) {
                                        saveMessage =
                                            "Unable to save scan history."
                                    }

                                } catch (exception: CancellationException) {
                                    throw exception
                                } catch (_: Exception) {
                                    intelligenceMessage =
                                        "Scan could not be completed. Please try again."
                                    saveMessage = null
                                } finally {
                                    isScanning = false
                                }
                            }
                        }
                    },
                    enabled = urlInput.isNotBlank() && !isScanning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        if (isScanning) "CHECKING..." else "ANALYZE URL",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // SMS Scanner entry
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("02", color = teal, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "SMS Scam Detection",
                        color = white,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    "Inspect suspicious messages for phishing, credential theft and payment fraud.",
                    color = muted,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )

                Spacer(modifier = Modifier.height(15.dp))

                OutlinedButton(
                    onClick = onNavigateToSms,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        "OPEN SMS DETECTION",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Detailed URL result
        analysisResult?.let { result ->

            val riskColor = when (result.threatLevel) {
                ThreatLevel.SAFE -> RiskGreen
                ThreatLevel.SUSPICIOUS -> RiskAmber
                ThreatLevel.DANGEROUS -> RiskRed
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Risk overview
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {

                    Text(
                        "THREAT OVERVIEW",
                        color = teal,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        result.threatLevel.name,
                        color = riskColor,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        "Overall risk assessment",
                        color = muted,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            "${result.riskScore}",
                            color = white,
                            fontSize = 38.sp,
                            fontWeight = FontWeight.ExtraBold
                        )

                        Text(
                            " / 100",
                            color = muted,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(
                                bottom = 7.dp,
                                start = 4.dp
                            )
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        Text(
                            when {
                                result.riskScore >= 60 -> "HIGH RISK"
                                result.riskScore >= 20 -> "MODERATE RISK"
                                else -> "LOW RISK"
                            },
                            color = riskColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .background(
                                muted.copy(alpha = 0.18f),
                                RoundedCornerShape(10.dp)
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(
                                    result.riskScore.coerceIn(0, 100) / 100f
                                )
                                .fillMaxHeight()
                                .background(
                                    riskColor,
                                    RoundedCornerShape(10.dp)
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        "Scanned destination",
                        color = muted,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        result.url,
                        color = white,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Risk factor breakdown
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {

                    Text(
                        "RISK INDICATOR BREAKDOWN",
                        color = teal,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Signals identified by the local URL analysis engine.",
                        color = muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    Spacer(modifier = Modifier.height(15.dp))

                    if (result.riskFactors.isEmpty()) {
                        Text(
                            "No local risk indicators contributed to this score.",
                            color = muted,
                            fontSize = 13.sp
                        )
                    } else {
                        result.riskFactors.forEachIndexed { index, factor ->

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .background(
                                            teal.copy(alpha = 0.12f),
                                            RoundedCornerShape(9.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${index + 1}",
                                        color = teal,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Spacer(modifier = Modifier.width(11.dp))

                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        factor.category,
                                        color = white,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        factor.explanation,
                                        color = muted,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    "+${factor.points}",
                                    color = riskColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (index != result.riskFactors.lastIndex) {
                                Spacer(modifier = Modifier.height(15.dp))
                                HorizontalDivider(
                                    color = muted.copy(alpha = 0.15f)
                                )
                                Spacer(modifier = Modifier.height(15.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        "Points above represent local rule-engine indicators. The final score is capped at 100.",
                        color = muted,
                        fontSize = 10.sp,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // URLhaus intelligence
            val intelligenceColor = when {
                intelligenceMessage?.contains(
                    "MALICIOUS",
                    ignoreCase = true
                ) == true -> RiskRed

                intelligenceMessage?.contains(
                    "NOT FOUND",
                    ignoreCase = true
                ) == true -> RiskAmber

                else -> teal
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {

                    Text(
                        "EXTERNAL THREAT INTELLIGENCE",
                        color = teal,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(
                                    intelligenceColor,
                                    RoundedCornerShape(50)
                                )
                        )

                        Spacer(modifier = Modifier.width(9.dp))

                        Text(
                            "URLhaus database",
                            color = white,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        intelligenceMessage
                            ?: "Threat intelligence lookup pending.",
                        color = intelligenceColor,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        "A database match provides an external threat signal. No match does not establish that a website is safe.",
                        color = muted,
                        fontSize = 11.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Recommendation
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {

                    Text(
                        "SECURITY RECOMMENDATION",
                        color = teal,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        result.recommendation,
                        color = white,
                        fontSize = 13.sp,
                        lineHeight = 21.sp
                    )

                    Spacer(modifier = Modifier.height(15.dp))

                    saveMessage?.let { message ->
                        Text(
                            message,
                            color = if (message.startsWith("✓")) {
                                RiskGreen
                            } else {
                                muted
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Protection status
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {

                Text(
                    "Protection Status",
                    color = white,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                DetectionStatusRow(
                    "Protection session",
                    if (protectionActive) "Enabled" else "Inactive"
                )

                DetectionStatusRow(
                    "URL analysis engine",
                    "Available"
                )

                DetectionStatusRow(
                    "URLhaus intelligence",
                    "Backend connected"
                )

                DetectionStatusRow(
                    "SMS detection",
                    "Available"
                )

                DetectionStatusRow(
                    "Live audio detection",
                    "Coming soon"
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onToggleProtection,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                if (protectionActive) "STOP PROTECTION"
                else "START PROTECTION",
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(15.dp))

        Text(
            "ScamShield combines local URL pattern analysis with URLhaus threat intelligence when the backend is available. A SAFE result does not guarantee that a website is trustworthy.",
            color = muted,
            fontSize = 11.sp,
            lineHeight = 17.sp
        )

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun DetectionStatusRow(
    label: String,
    status: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )

        Text(
            status,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
