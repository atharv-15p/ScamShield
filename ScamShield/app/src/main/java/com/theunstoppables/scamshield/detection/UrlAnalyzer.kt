package com.theunstoppables.scamshield.detection

import java.net.IDN
import java.net.URI
import java.util.Locale

enum class ThreatLevel {
    SAFE,
    SUSPICIOUS,
    DANGEROUS
}

data class UrlRiskIndicator(
    val category: String,
    val points: Int,
    val explanation: String
)

data class UrlAnalysisResult(
    val url: String,
    val threatLevel: ThreatLevel,
    val riskScore: Int,
    val warnings: List<String>,
    val recommendation: String,
    val riskFactors: List<UrlRiskIndicator> = emptyList()
)

object UrlAnalyzer {

    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "is.gd",
        "cutt.ly", "rb.gy", "shorturl.at",
        "ow.ly", "rebrand.ly"
    )

    private val suspiciousKeywords = listOf(
        "login", "verify", "account", "password",
        "banking", "wallet", "free-gift", "claim-prize",
        "urgent", "update-payment", "kyc", "signin",
        "secure-update", "account-verification"
    )

    private val riskyExtensions = setOf(
        ".apk", ".exe", ".zip", ".scr",
        ".bat", ".cmd", ".msi", ".jar"
    )

    fun analyze(input: String): UrlAnalysisResult {

        val url = input.trim()
        val warnings = mutableListOf<String>()
        val factors = mutableListOf<UrlRiskIndicator>()
        var score = 0

        if (url.isBlank()) {
            return invalidResult(url, "No URL was provided.")
        }

        val normalizedUrl = if (
            url.startsWith("http://", true) ||
            url.startsWith("https://", true)
        ) {
            url
        } else {
            "https://$url"
        }

        val uri = try {
            URI(normalizedUrl)
        } catch (_: Exception) {
            null
        }

        if (uri == null) {
            return invalidResult(url, "URL format is invalid.")
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val rawHost = uri.host

        if (
            scheme !in listOf("http", "https") ||
            rawHost.isNullOrBlank()
        ) {
            return invalidResult(
                url,
                "URL does not contain a valid HTTP or HTTPS hostname."
            )
        }

        val host = try {
            IDN.toASCII(rawHost).lowercase(Locale.ROOT)
        } catch (_: Exception) {
            return invalidResult(
                url,
                "Domain contains invalid or unsupported characters."
            )
        }

        fun flag(
            category: String,
            points: Int,
            explanation: String
        ) {
            score += points
            warnings.add(explanation)
            factors.add(
                UrlRiskIndicator(
                    category = category,
                    points = points,
                    explanation = explanation
                )
            )
        }

        if (scheme == "http") {
            flag(
                "Connection security",
                10,
                "Uses HTTP instead of HTTPS. Data may not be encrypted in transit."
            )
        }

        val isIpv4 = Regex(
            """^(?:\d{1,3}\.){3}\d{1,3}$"""
        ).matches(host)

        if (isIpv4) {
            flag(
                "IP-based destination",
                25,
                "Uses an IP address instead of a conventional domain name."
            )
        }

        if (host.contains("xn--")) {
            flag(
                "Domain encoding",
                20,
                "Domain contains Punycode encoding. Check carefully for lookalike characters."
            )
        }

        if (uri.rawUserInfo != null) {
            flag(
                "URL disguise",
                25,
                "URL contains user-information fields that may disguise its real destination."
            )
        }

        if (host in shorteners) {
            flag(
                "Shortened destination",
                20,
                "Uses a URL-shortening service that hides the final destination."
            )
        }

        val pathAndQuery = (
                (uri.rawPath ?: "") + "?" + (uri.rawQuery ?: "")
                ).lowercase(Locale.ROOT)

        val matchedKeywords = suspiciousKeywords.filter {
            pathAndQuery.contains(it)
        }

        if (matchedKeywords.isNotEmpty()) {
            flag(
                "Suspicious keywords",
                12,
                "Contains suspicious URL terms: ${matchedKeywords.joinToString(", ")}."
            )
        }

        val path = uri.path?.lowercase(Locale.ROOT) ?: ""

        if (riskyExtensions.any { path.endsWith(it) }) {
            flag(
                "Risky download",
                30,
                "Points to a potentially risky executable or downloadable file type."
            )
        }

        val domainParts = host.split(".")

        if (domainParts.size > 4) {
            flag(
                "Domain structure",
                10,
                "Contains an unusually large number of domain levels."
            )
        }

        if (normalizedUrl.length > 150) {
            flag(
                "URL length",
                10,
                "URL is unusually long and deserves additional verification."
            )
        }

        if (host.contains("--")) {
            flag(
                "Domain formatting",
                8,
                "Domain contains repeated hyphens. Verify that it belongs to the claimed organization."
            )
        }

        score = score.coerceIn(0, 100)

        val threatLevel = when {
            score >= 60 -> ThreatLevel.DANGEROUS
            score >= 20 -> ThreatLevel.SUSPICIOUS
            else -> ThreatLevel.SAFE
        }

        if (warnings.isEmpty()) {
            warnings.add(
                "No obvious suspicious URL patterns were detected by the local rule engine."
            )
        }

        val recommendation = when (threatLevel) {
            ThreatLevel.SAFE ->
                "No major warning signs were detected. This does not guarantee that the website is legitimate. Verify the domain before sharing sensitive information."

            ThreatLevel.SUSPICIOUS ->
                "Potentially suspicious URL indicators detected. Avoid entering passwords, OTPs or banking details until the destination is independently verified."

            ThreatLevel.DANGEROUS ->
                "High-risk URL indicators detected. Do not open the link or download files from it. Verify the source through an official channel."
        }

        return UrlAnalysisResult(
            url = url,
            threatLevel = threatLevel,
            riskScore = score,
            warnings = warnings.distinct(),
            recommendation = recommendation,
            riskFactors = factors
        )
    }

    private fun invalidResult(
        url: String,
        reason: String
    ): UrlAnalysisResult {
        return UrlAnalysisResult(
            url = url,
            threatLevel = ThreatLevel.SUSPICIOUS,
            riskScore = 50,
            warnings = listOf(reason),
            recommendation = "Do not open this URL until its format and destination have been verified."
        )
    }

    fun runSampleTests() {
        val testUrls = listOf(
            "https://google.com",
            "http://example.com/login",
            "http://192.168.1.10/verify-account",
            "https://bit.ly/example",
            "https://example.com/download/app.apk",
            "https://example.com"
        )

        testUrls.forEach { testUrl ->
            val result = analyze(testUrl)

            println("URL: ${result.url}")
            println("Threat: ${result.threatLevel}")
            println("Risk Score: ${result.riskScore}")
            println("Warnings: ${result.warnings}")
            println("Risk Factors: ${result.riskFactors}")
            println("Recommendation: ${result.recommendation}")
            println("---------------------------")
        }
    }
}
