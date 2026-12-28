package com.theunstoppables.scamshield.sms

enum class SmsThreatLevel {
    SAFE,
    SUSPICIOUS,
    DANGEROUS
}

data class SmsRiskIndicator(
    val category: String,
    val points: Int,
    val explanation: String
)

data class SmsAnalysisResult(
    val message: String,
    val threatLevel: SmsThreatLevel,
    val riskScore: Int,
    val warnings: List<String>,
    val recommendation: String,
    val riskFactors: List<SmsRiskIndicator> = emptyList()
)

object SmsAnalyzer {

    private val credentialTheftPatterns = listOf(
        "share your otp", "send otp", "share otp",
        "provide otp", "tell us your otp", "enter your otp",
        "share your password", "send your password",
        "share your upi pin", "share your pin",
        "provide your cvv", "share your cvv",
        "card details", "enter your banking details",
        "provide your banking details", "share your banking details"
    )

    private val kycFraudPatterns = listOf(
        "kyc expired", "update your kyc", "verify your kyc",
        "complete your kyc", "kyc verification",
        "pan card update", "aadhaar verification",
        "bank account will be blocked", "account will be blocked",
        "account suspended", "account blocked"
    )

    private val financialFraudPatterns = listOf(
        "approve collect request", "upi collect request",
        "scan qr to receive", "scan qr to get money",
        "pay registration fee", "pay processing fee",
        "refund fee", "send money to receive",
        "transfer money immediately"
    )

    private val remoteAccessPatterns = listOf(
        "install anydesk", "install teamviewer",
        "install remote access", "download remote access app",
        "share your screen", "enable screen sharing",
        "give remote access"
    )

    private val urgencyPatterns = listOf(
        "immediately", "within 24 hours", "act now",
        "urgent", "last warning", "final notice",
        "today only", "account will be closed"
    )

    private val rewardPatterns = listOf(
        "claim your prize", "you have won", "free reward",
        "lottery winner", "congratulations", "cashback reward",
        "claim your gift", "lucky winner"
    )

    private val impersonationPatterns = listOf(
        "customer care", "bank officer", "rbi officer",
        "police department", "income tax department",
        "government verification", "official bank representative"
    )

    private val urlPattern = Regex(
        """(?i)\b(?:https?://|www\.)[^\s<>()]+"""
    )

    fun analyze(input: String): SmsAnalysisResult {

        val message = input.trim()
        val text = message.lowercase()

        if (message.isBlank()) {
            return SmsAnalysisResult(
                message = "",
                threatLevel = SmsThreatLevel.SAFE,
                riskScore = 0,
                warnings = listOf("Please enter a message to analyze."),
                recommendation = "Enter an SMS message before scanning."
            )
        }

        val warnings = mutableListOf<String>()
        val factors = mutableListOf<SmsRiskIndicator>()
        var score = 0

        fun addIndicator(
            category: String,
            points: Int,
            explanation: String
        ) {
            score += points
            warnings.add(explanation)
            factors.add(
                SmsRiskIndicator(
                    category = category,
                    points = points,
                    explanation = explanation
                )
            )
        }

        if (
            credentialTheftPatterns.any { text.contains(it) } ||
            (
                    text.contains("otp") &&
                            (
                                    text.contains("share") ||
                                            text.contains("send") ||
                                            text.contains("reveal") ||
                                            text.contains("enter") ||
                                            text.contains("provide") ||
                                            text.contains("request")
                                    )
                    ) ||
            (
                    text.contains("upi pin") &&
                            (
                                    text.contains("share") ||
                                            text.contains("provide") ||
                                            text.contains("enter")
                                    )
                    )
        ) {
            addIndicator(
                "Credential theft",
                35,
                "Possible attempt to obtain OTP, UPI PIN or sensitive banking credentials."
            )
        }

        if (kycFraudPatterns.any { text.contains(it) }) {
            addIndicator(
                "KYC / banking fraud",
                25,
                "Contains banking or KYC-related account threat indicators."
            )
        }

        if (financialFraudPatterns.any { text.contains(it) }) {
            addIndicator(
                "Financial manipulation",
                30,
                "Contains suspicious payment, QR-code or UPI transaction instructions."
            )
        }

        if (remoteAccessPatterns.any { text.contains(it) }) {
            addIndicator(
                "Remote access",
                35,
                "Requests remote device access or screen sharing."
            )
        }

        if (urgencyPatterns.any { text.contains(it) }) {
            addIndicator(
                "Urgency tactics",
                10,
                "Uses urgency or pressure to encourage immediate action."
            )
        }

        if (rewardPatterns.any { text.contains(it) }) {
            addIndicator(
                "Prize / reward claim",
                15,
                "Contains an unexpected reward, lottery or prize claim."
            )
        }

        if (impersonationPatterns.any { text.contains(it) }) {
            addIndicator(
                "Possible impersonation",
                10,
                "Mentions an organization or authority in a potentially deceptive context."
            )
        }

        if (urlPattern.containsMatchIn(message)) {
            addIndicator(
                "Embedded web link",
                15,
                "Contains a web link. Its destination has not been verified."
            )
        }

        if (
            text.contains("bit.ly/") ||
            text.contains("tinyurl.com/") ||
            text.contains("t.co/")
        ) {
            addIndicator(
                "Shortened link",
                10,
                "Contains a shortened link that hides its final destination."
            )
        }

        score = score.coerceIn(0, 100)

        val threatLevel = when {
            score >= 65 -> SmsThreatLevel.DANGEROUS
            score >= 30 -> SmsThreatLevel.SUSPICIOUS
            else -> SmsThreatLevel.SAFE
        }

        if (warnings.isEmpty()) {
            warnings.add(
                "No known suspicious patterns were detected by the local rule engine."
            )
        }

        val recommendation = when (threatLevel) {
            SmsThreatLevel.DANGEROUS ->
                "High-risk indicators detected. Do not click links, share OTPs, disclose banking credentials or transfer money. Verify the request through the organization's official channel."

            SmsThreatLevel.SUSPICIOUS ->
                "Potential scam indicators detected. Do not act immediately. Independently verify the sender and request before sharing information or making payments."

            SmsThreatLevel.SAFE ->
                "No major scam indicators were detected. This does not guarantee that the message is genuine. Verify unexpected requests independently."
        }

        return SmsAnalysisResult(
            message = message,
            threatLevel = threatLevel,
            riskScore = score,
            warnings = warnings.distinct(),
            recommendation = recommendation,
            riskFactors = factors
        )
    }
}
