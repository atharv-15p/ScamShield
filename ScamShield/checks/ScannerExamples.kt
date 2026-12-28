import com.theunstoppables.scamshield.detection.UrlAnalyzer
import com.theunstoppables.scamshield.sms.SmsAnalyzer

// Direct calls to the two pure Kotlin analyzers. No URL is opened or submitted.
fun main() {
    val urls = listOf("https://example.org", "http://example.org/login", "http://192.0.2.10/verify-account/app.apk", "invalid url")
    val messages = listOf("Your books are ready for collection.", "Please share your OTP", "Urgent! Share your OTP and install AnyDesk immediately.")
    for (input in urls) {
        val r = UrlAnalyzer.analyze(input)
        println(listOf("URL", input, r.threatLevel, r.riskScore, r.riskFactors.joinToString(" | ") { "${it.category} +${it.points}" }, r.warnings.joinToString(" / "), r.recommendation).joinToString("\t"))
    }
    for (input in messages) {
        val r = SmsAnalyzer.analyze(input)
        println(listOf("SMS", input, r.threatLevel, r.riskScore, r.riskFactors.joinToString(" | ") { "${it.category} +${it.points}" }, r.warnings.joinToString(" / "), r.recommendation).joinToString("\t"))
    }
}
