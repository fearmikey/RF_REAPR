package com.fearmikey.rf_reapr.domain.service

import com.fearmikey.rf_reapr.domain.model.FindingTools
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * CVSS v3.1 base-score calculator (FIRST specification, section 7). Pure Kotlin.
 *
 * Accepts the base metrics of a v3.0/v3.1 vector, with or without the `CVSS:3.x/` prefix,
 * in any order. Temporal and environmental metrics are accepted and ignored.
 */
object CvssCalculator {

    data class Result(
        /** Canonical `CVSS:3.1/AV:…/A:…` form (base metrics only, in specification order). */
        val vector: String,
        val score: Double,
        /** None / Low / Medium / High / Critical (qualitative severity rating scale). */
        val rating: String
    )

    private val baseOrder = listOf("AV", "AC", "PR", "UI", "S", "C", "I", "A")
    private val allowed = mapOf(
        "AV" to "NALP", "AC" to "LH", "PR" to "NLH", "UI" to "NR", "S" to "UC", "C" to "HLN", "I" to "HLN", "A" to "HLN"
    )

    /** Null when [vector] is not a complete, valid CVSS 3.x base vector. */
    fun parse(vector: String?): Result? {
        val text = vector?.trim()?.uppercase().orEmpty()
        if (text.isEmpty()) return null
        val body = when {
            text.startsWith("CVSS:3.0/") || text.startsWith("CVSS:3.1/") -> text.substring(9)
            text.startsWith("CVSS:") -> return null
            else -> text
        }
        val metrics = HashMap<String, Char>()
        for (part in body.split('/')) {
            val name = part.substringBefore(':', "")
            val value = part.substringAfter(':', "")
            if (name.isEmpty() || value.isEmpty()) return null
            val valid = allowed[name] ?: continue // temporal / environmental metric
            if (value.length != 1 || value[0] !in valid || name in metrics) return null
            metrics[name] = value[0]
        }
        if (baseOrder.any { it !in metrics }) return null

        val scopeChanged = metrics.getValue("S") == 'C'
        val av = when (metrics.getValue("AV")) { 'N' -> 0.85; 'A' -> 0.62; 'L' -> 0.55; else -> 0.2 }
        val ac = if (metrics.getValue("AC") == 'L') 0.77 else 0.44
        val pr = when (metrics.getValue("PR")) {
            'N' -> 0.85
            'L' -> if (scopeChanged) 0.68 else 0.62
            else -> if (scopeChanged) 0.5 else 0.27
        }
        val ui = if (metrics.getValue("UI") == 'N') 0.85 else 0.62
        fun cia(key: String) = when (metrics.getValue(key)) { 'H' -> 0.56; 'L' -> 0.22; else -> 0.0 }

        val iss = 1 - (1 - cia("C")) * (1 - cia("I")) * (1 - cia("A"))
        val impact = if (scopeChanged) 7.52 * (iss - 0.029) - 3.25 * (iss - 0.02).pow(15) else 6.42 * iss
        val exploitability = 8.22 * av * ac * pr * ui
        val score = when {
            impact <= 0 -> 0.0
            scopeChanged -> roundUp(min(1.08 * (impact + exploitability), 10.0))
            else -> roundUp(min(impact + exploitability, 10.0))
        }
        val canonical = "CVSS:3.1/" + baseOrder.joinToString("/") { "$it:${metrics.getValue(it)}" }
        return Result(canonical, score, rating(score))
    }

    fun score(vector: String?): Double? = parse(vector)?.score

    fun rating(score: Double): String = when {
        score <= 0.0 -> "None"
        score < 4.0 -> "Low"
        score < 7.0 -> "Medium"
        score < 9.0 -> "High"
        else -> "Critical"
    }

    /** The app's severity scale for a CVSS score (there is no "None" level; 0.0 maps to LOW). */
    fun riskLevel(score: Double): RiskLevel = when {
        score >= 9.0 -> RiskLevel.CRITICAL
        score >= 7.0 -> RiskLevel.HIGH
        score >= 4.0 -> RiskLevel.MEDIUM
        else -> RiskLevel.LOW
    }

    /** "Roundup" from the specification: smallest one-decimal number >= input, immune to float noise. */
    private fun roundUp(input: Double): Double {
        val scaled = (input * 100_000).roundToLong()
        return if (scaled % 10_000 == 0L) scaled / 100_000.0 else (floor(scaled / 10_000.0) + 1) / 10.0
    }
}

/**
 * Default CWE for findings the tools produce, so exports (DefectDojo, CSV, JSON) carry a
 * weakness class without manual triage. Matching is by tool and stable title keywords;
 * anything not listed stays unclassified rather than getting a misleading id, and a value
 * set by the auditor is never overwritten.
 */
object CweCatalog {

    /** Short names for the ids this app assigns or commonly sees (shown next to the number). */
    private val names = mapOf(
        200 to "Exposure of Sensitive Information",
        284 to "Improper Access Control",
        287 to "Improper Authentication",
        290 to "Authentication Bypass by Spoofing",
        295 to "Improper Certificate Validation",
        300 to "Channel Accessible by Non-Endpoint",
        306 to "Missing Authentication for Critical Function",
        311 to "Missing Encryption of Sensitive Data",
        319 to "Cleartext Transmission of Sensitive Information",
        326 to "Inadequate Encryption Strength",
        327 to "Use of a Broken or Risky Cryptographic Algorithm",
        345 to "Insufficient Verification of Data Authenticity",
        614 to "Sensitive Cookie Without 'Secure' Attribute",
        668 to "Exposure of Resource to Wrong Sphere",
        693 to "Protection Mechanism Failure",
        732 to "Incorrect Permission Assignment for Critical Resource",
        798 to "Use of Hard-coded Credentials",
        942 to "Permissive Cross-domain Policy with Untrusted Domains",
        1021 to "Improper Restriction of Rendered UI Layers or Frames",
        1104 to "Use of Unmaintained Third Party Components",
        1392 to "Use of Default Credentials",
        1395 to "Dependency on Vulnerable Third-Party Component"
    )

    fun name(cwe: Int): String? = names[cwe]

    fun label(cwe: Int): String = "CWE-$cwe" + (names[cwe]?.let { ": $it" } ?: "")

    /** Accepts "79", "CWE-79" or "cwe 79"; null when it is not a positive CWE number. */
    fun parseId(text: String?): Int? =
        idPattern.matchEntire(text?.trim().orEmpty())?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }

    private val idPattern = Regex("(?:CWE[-: ]?)?(\\d{1,5})", RegexOption.IGNORE_CASE)

    fun defaultFor(tool: String, title: String): Int? {
        val t = title.lowercase()
        fun has(vararg words: String) = words.any { it in t }
        return when (tool) {
            FindingTools.TLS -> when {
                has("certificate") -> 295
                has("cipher") -> 327
                else -> 326 // deprecated protocol versions
            }
            FindingTools.SNMP -> if (has("default", "community")) 1392 else 200
            FindingTools.PORT_SCANNER, FindingTools.NMAP, FindingTools.SHODAN -> when {
                has("cve-") -> 1395
                has("telnet", "ftp", "tftp", "http exposed", "vnc", "rsh", "rlogin") -> 319
                else -> 668
            }
            FindingTools.UPNP -> 284
            FindingTools.DNS_AUDIT -> 345
            FindingTools.ARP -> 290
            FindingTools.WIFI -> when {
                // A look-alike access point is an attack, not a weakness class of this network.
                has("evil twin") -> null
                has("open") -> 311
                else -> 326
            }
            FindingTools.CAPTIVE_PORTAL -> 300
            FindingTools.WEB -> when {
                has("cookie") -> 614
                has("cors") -> 942
                has("frame", "clickjack") -> 1021
                else -> 693
            }
            FindingTools.CLOUD -> 732
            // Breaches, trackers, unknown devices, cell anomalies, takeover hints and manual
            // findings have no single fitting weakness class: left for the auditor.
            else -> null
        }
    }
}
