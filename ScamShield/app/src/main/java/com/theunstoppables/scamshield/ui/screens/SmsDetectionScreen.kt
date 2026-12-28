
package com.theunstoppables.scamshield.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.theunstoppables.scamshield.data.local.ScamShieldDatabase
import com.theunstoppables.scamshield.data.repository.ScanHistoryRepository
import com.theunstoppables.scamshield.sms.SmsAnalyzer
import com.theunstoppables.scamshield.sms.SmsThreatLevel
import kotlinx.coroutines.launch

@Composable
fun SmsDetectionScreen() {

    var message by remember { mutableStateOf("") }

    var result by remember {
        mutableStateOf<com.theunstoppables.scamshield.sms.SmsAnalysisResult?>(null)
    }

    val context = LocalContext.current

    val repository = remember {
        ScanHistoryRepository(
            ScamShieldDatabase.getDatabase(context).scanHistoryDao()
        )
    }

    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // HEADER

        Text(
            text = "SMS THREAT INTELLIGENCE",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Analyze suspicious messages and identify potential social engineering attacks.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // SMS INPUT

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                    alpha = 0.45f
                )
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    text = "MESSAGE ANALYZER",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = it
                        result = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp),
                    label = { Text("Enter SMS message") },
                    placeholder = {
                        Text("Paste your SMS message here...")
                    }
                )

                Button(
                    onClick = {
                        val analysis = SmsAnalyzer.analyze(message)
                        result = analysis

                        coroutineScope.launch {
                            try {
                                repository.saveSmsScan(analysis)

                                Toast.makeText(
                                    context,
                                    "SMS scan saved to Detection History",
                                    Toast.LENGTH_SHORT
                                ).show()

                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Could not save SMS scan",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = message.isNotBlank()
                ) {
                    Text("ANALYZE MESSAGE")
                }
            }
        }

        // ANALYSIS RESULTS

        result?.let { analysis ->

            val threatColor = when (analysis.threatLevel) {
                SmsThreatLevel.SAFE -> Color(0xFF20C997)
                SmsThreatLevel.SUSPICIOUS -> Color(0xFFFFB74D)
                SmsThreatLevel.DANGEROUS -> Color(0xFFFF5252)
            }

            HorizontalDivider()

            Text(
                text = "THREAT ASSESSMENT",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // RISK SCORE CARD

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = threatColor.copy(alpha = 0.12f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = "DETECTED THREAT LEVEL",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = analysis.threatLevel.name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = threatColor
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Risk Score",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            text = "${analysis.riskScore}/100",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = threatColor
                        )
                    }

                    LinearProgressIndicator(
                        progress = {
                            (analysis.riskScore.coerceIn(0, 100) / 100f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp),
                        color = threatColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Text(
                        text = when (analysis.threatLevel) {
                            SmsThreatLevel.SAFE ->
                                "No significant scam indicators were detected by the current rules."

                            SmsThreatLevel.SUSPICIOUS ->
                                "Potential scam indicators were identified. Verify the message before taking action."

                            SmsThreatLevel.DANGEROUS ->
                                "Multiple or high-risk indicators were detected. Avoid interacting with this message."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // RISK FACTOR BREAKDOWN

            Text(
                text = "THREAT INDICATORS",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (analysis.riskFactors.isEmpty()) {

                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No specific risk indicators were triggered by the current detection rules.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

            } else {

                analysis.riskFactors.forEach { factor ->

                    Card(
                        modifier = Modifier.fillMaxWidth()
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
                                    text = factor.category,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )

                                Text(
                                    text = "+${factor.points} points",
                                    color = threatColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = factor.explanation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // WARNINGS

            Text(
                text = "SECURITY WARNINGS",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    if (analysis.warnings.isEmpty()) {

                        Text(
                            text = "No warnings generated.",
                            style = MaterialTheme.typography.bodyMedium
                        )

                    } else {

                        analysis.warnings.forEach { warning ->
                            Text(
                                text = "• $warning",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            // RECOMMENDATION

            Text(
                text = "SECURITY RECOMMENDATION",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(
                        alpha = 0.45f
                    )
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    Text(
                        text = "RECOMMENDED ACTION",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = analysis.recommendation,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            Text(
                text = "Detection is based on locally implemented rule-based analysis. A SAFE result does not guarantee that a message is legitimate.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
