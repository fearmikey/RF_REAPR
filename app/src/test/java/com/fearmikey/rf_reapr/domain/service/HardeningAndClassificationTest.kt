package com.fearmikey.rf_reapr.domain.service

import com.fearmikey.rf_reapr.data.local.FavoriteToolsMigration
import com.fearmikey.rf_reapr.data.local.SecretCodec
import com.fearmikey.rf_reapr.domain.model.AuditCheck
import com.fearmikey.rf_reapr.domain.model.AuditConfig
import com.fearmikey.rf_reapr.domain.model.AuditPreset
import com.fearmikey.rf_reapr.domain.model.AuditRunState
import com.fearmikey.rf_reapr.domain.model.AuditStepState
import com.fearmikey.rf_reapr.domain.model.AuditStepStatus
import com.fearmikey.rf_reapr.domain.model.BleDevice
import com.fearmikey.rf_reapr.domain.model.Finding
import com.fearmikey.rf_reapr.domain.model.FindingDraft
import com.fearmikey.rf_reapr.domain.model.FindingStatus
import com.fearmikey.rf_reapr.domain.model.FindingTools
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Covers the data-protection and findings-classification work: encrypted settings values,
 * the app-lock policy, strict scope, CVSS / CWE, UDP probes, the extra Audit Mode checks
 * and the favorites migration.
 */
class HardeningAndClassificationTest {

    // ---- SecretCodec ---------------------------------------------------------------------

    private fun aesKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun secretsRoundTripAndNeverStoreThePlaintext() {
        val key = aesKey()
        val codec = SecretCodec { key }
        val stored = codec.encrypt("shodan_api_key", "s3cr3t-key-value")
        assertTrue(SecretCodec.isEncrypted(stored))
        assertFalse(stored.contains("s3cr3t"))
        assertEquals("s3cr3t-key-value", codec.decrypt("shodan_api_key", stored))
        // A fresh IV every time: the same secret never produces the same ciphertext twice.
        assertNotEquals(stored, codec.encrypt("shodan_api_key", "s3cr3t-key-value"))
    }

    @Test
    fun secretsAreBoundToTheirSlotAndKeyAndDetectTampering() {
        val key = aesKey()
        val codec = SecretCodec { key }
        val stored = codec.encrypt("hibp_api_key", "value")
        assertNull("moved to another slot", codec.decrypt("shodan_api_key", stored))
        assertNull("wrong key", SecretCodec { aesKey() }.decrypt("hibp_api_key", stored))
        val flipped = stored.dropLast(2) + if (stored.endsWith("A=")) "B=" else "A="
        assertNull("modified ciphertext", codec.decrypt("hibp_api_key", flipped))
        assertNull("legacy plaintext is not an envelope", codec.decrypt("hibp_api_key", "plain-old-key"))
        assertFalse(SecretCodec.isEncrypted("plain-old-key"))
        assertFalse(SecretCodec.isEncrypted(null))
    }

    // ---- App lock ------------------------------------------------------------------------

    @Test
    fun appLockStartsLockedAndRelocksOnlyAfterTheGracePeriod() {
        var now = 0L
        val policy = AppLockPolicy(graceMillis = 60_000) { now }
        policy.start(enabled = true)
        assertTrue(policy.locked.value)
        policy.unlock()
        assertFalse(policy.locked.value)

        policy.onBackground()
        now += 59_000
        policy.onForeground()
        assertFalse("a short trip to a file picker must not re-lock", policy.locked.value)

        policy.onBackground()
        now += 60_000
        policy.onForeground()
        assertTrue(policy.locked.value)
    }

    @Test
    fun appLockDisabledNeverLocksAndEnablingDoesNotLockTheCurrentSession() {
        var now = 0L
        val policy = AppLockPolicy(graceMillis = 1_000) { now }
        policy.start(enabled = false)
        policy.onBackground()
        now += 10_000
        policy.onForeground()
        assertFalse(policy.locked.value)

        policy.setEnabled(true)
        assertFalse("the user just authenticated to turn it on", policy.locked.value)
        policy.onBackground()
        now += 10_000
        policy.onForeground()
        assertTrue(policy.locked.value)

        policy.setEnabled(false)
        assertFalse("turning the lock off releases it", policy.locked.value)
    }

    // ---- Strict scope --------------------------------------------------------------------

    @Test
    fun strictScopeBlocksOnlyDefiniteOutOfScopeVerdicts() {
        val blocked = setOf(ScopeMatcher.Verdict.OUT_OF_SCOPE, ScopeMatcher.Verdict.EXCLUDED)
        ScopeMatcher.Verdict.entries.forEach { verdict ->
            assertEquals(verdict.name, verdict in blocked, ScopeGate.isBlocked(verdict, strict = true))
            assertFalse("never blocks when strict scope is off", ScopeGate.isBlocked(verdict, strict = false))
        }
    }

    // ---- CVSS / CWE ----------------------------------------------------------------------

    @Test
    fun cvssBaseScoresMatchTheSpecification() {
        val cases = mapOf(
            "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H" to 9.8,
            "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:C/C:H/I:H/A:H" to 10.0,
            "CVSS:3.1/AV:N/AC:L/PR:N/UI:R/S:C/C:L/I:L/A:N" to 6.1,
            "CVSS:3.0/AV:L/AC:L/PR:L/UI:N/S:U/C:H/I:H/A:H" to 7.8,
            "AV:N/AC:H/PR:N/UI:N/S:U/C:H/I:N/A:N" to 5.9,
            "AV:N/AC:L/PR:N/UI:N/S:U/C:L/I:N/A:N" to 5.3,
            "AV:N/AC:L/PR:L/UI:N/S:C/C:H/I:H/A:H" to 9.9,
            "AV:P/AC:H/PR:H/UI:R/S:U/C:L/I:N/A:N" to 1.6,
            "AV:N/AC:L/PR:N/UI:N/S:U/C:N/I:N/A:N" to 0.0
        )
        cases.forEach { (vector, expected) -> assertEquals(vector, expected, CvssCalculator.score(vector)!!, 0.0001) }
    }

    @Test
    fun cvssParsingIsStrictAndCanonicalises() {
        val parsed = CvssCalculator.parse(" a:h/i:h/c:h/s:u/ui:n/pr:n/ac:l/av:n/E:P ")!!
        assertEquals("CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", parsed.vector)
        assertEquals("Critical", parsed.rating)
        assertEquals(RiskLevel.CRITICAL, CvssCalculator.riskLevel(parsed.score))
        listOf(
            null, "", "AV:N", "AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H", "AV:X/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H",
            "CVSS:2.0/AV:N/AC:L/Au:N/C:P/I:P/A:P", "AV:N/AV:L/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", "not a vector"
        ).forEach { assertNull(it, CvssCalculator.parse(it)) }
        assertEquals("None", CvssCalculator.rating(0.0))
        assertEquals("Medium", CvssCalculator.rating(6.9))
        assertEquals("High", CvssCalculator.rating(7.0))
    }

    @Test
    fun cweIdsParseAndToolDefaultsStayConservative() {
        assertEquals(319, CweCatalog.parseId("CWE-319"))
        assertEquals(79, CweCatalog.parseId(" cwe 79 "))
        assertEquals(1392, CweCatalog.parseId("1392"))
        listOf(null, "", "CWE-", "abc", "0", "-5").forEach { assertNull(it, CweCatalog.parseId(it)) }
        assertTrue(CweCatalog.label(319).startsWith("CWE-319: "))
        assertEquals("CWE-99999", CweCatalog.label(99999))

        assertEquals(319, CweCatalog.defaultFor(FindingTools.PORT_SCANNER, "Telnet exposed (23/tcp)"))
        assertEquals(1395, CweCatalog.defaultFor(FindingTools.PORT_SCANNER, "CVE-2024-6387 in SSH (22/tcp)"))
        assertEquals(295, CweCatalog.defaultFor(FindingTools.TLS, "Certificate: expired"))
        assertEquals(327, CweCatalog.defaultFor(FindingTools.TLS, "Weak cipher suites accepted"))
        assertEquals(326, CweCatalog.defaultFor(FindingTools.TLS, "TLSv1 enabled"))
        assertEquals(1392, CweCatalog.defaultFor(FindingTools.SNMP, "Default community string accepted"))
        // No single weakness class fits these, so they stay unclassified.
        assertNull(CweCatalog.defaultFor(FindingTools.WIFI, "Possible evil twin of \"corp\""))
        assertNull(CweCatalog.defaultFor(FindingTools.MANUAL, "Door left unlocked"))
        assertNull(CweCatalog.defaultFor(FindingTools.BLE, "Tile tracker nearby"))
    }

    private fun draft(title: String, cwe: Int? = null, cvss: String? = null) =
        FindingDraft(FindingTools.PORT_SCANNER, "10.0.0.5", RiskLevel.HIGH, title, "detail", cvssVector = cvss, cwe = cwe)

    @Test
    fun mergerAssignsDefaultsOnceThenLeavesClassificationToTheAuditor() {
        val first = FindingMerger.plan(null, listOf(draft("Telnet exposed (23/tcp)")), emptyMap(), now = 1_000).inserts.single()
        assertEquals(319, first.cwe)
        assertNull(first.cvssVector)

        // The auditor reclassifies; a re-scan (even one carrying its own values) must not undo that.
        val triaged = first.copy(id = 7, cwe = 200, cvssVector = "CVSS:3.1/AV:A/AC:L/PR:N/UI:N/S:U/C:H/I:N/A:N")
        val rescanned = FindingMerger.plan(
            null,
            listOf(draft("Telnet exposed (23/tcp)", cwe = 319, cvss = "AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H")),
            mapOf(triaged.fingerprint to triaged),
            now = 2_000
        ).updates.single()
        assertEquals(200, rescanned.cwe)
        assertEquals("CVSS:3.1/AV:A/AC:L/PR:N/UI:N/S:U/C:H/I:N/A:N", rescanned.cvssVector)
        assertEquals(2, rescanned.occurrences)

        // Findings recorded before classification existed are filled in on their next sighting.
        val legacy = first.copy(id = 8, cwe = null)
        val filled = FindingMerger.plan(null, listOf(draft("Telnet exposed (23/tcp)")), mapOf(legacy.fingerprint to legacy), 3_000).updates.single()
        assertEquals(319, filled.cwe)

        // A draft's vector is stored canonically; an invalid one is dropped rather than stored.
        val scored = FindingMerger.plan(null, listOf(draft("A", cvss = "av:n/ac:l/pr:n/ui:n/s:u/c:h/i:h/a:h")), emptyMap(), 1).inserts.single()
        assertEquals("CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", scored.cvssVector)
        assertNull(FindingMerger.plan(null, listOf(draft("B", cvss = "garbage")), emptyMap(), 1).inserts.single().cvssVector)
    }

    @Test
    fun exportsCarryClassification() {
        val finding = Finding(
            id = 1, projectId = null, fingerprint = "fp", tool = FindingTools.PORT_SCANNER, target = "10.0.0.5:23",
            severity = RiskLevel.HIGH, title = "Telnet exposed (23/tcp)", detail = "d", status = FindingStatus.OPEN,
            firstSeen = 0, lastSeen = 0, cvssVector = "CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H", cwe = 319
        )
        val plain = finding.copy(id = 2, fingerprint = "fp2", cvssVector = null, cwe = null)
        val report = EngagementReport("P", "", "", 0, listOf(finding, plain), emptyList(), 0, 0, 0, "1.0")

        val csv = FindingsExporter.toCsv(report.findings).lines()
        assertTrue(csv[0].endsWith(",cvss_vector,cvss_score,cwe"))
        assertTrue(csv[1].endsWith(",CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H,9.8,319"))
        assertTrue("unclassified rows keep the columns, empty", csv[2].endsWith(",,,"))

        val json = FindingsExporter.toJson(report)
        assertTrue(json.contains("\"cvssScore\": 9.8"))
        assertTrue(json.contains("\"cwe\": 319"))
        assertTrue(json.contains("\"cvssVector\": null"))

        val dojo = FindingsExporter.toDefectDojoJson(report)
        assertTrue(dojo.contains("\"cwe\": 319"))
        assertTrue(dojo.contains("\"cvssv3\": \"CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H\""))
        assertTrue(dojo.contains("\"cvssv3_score\": 9.8"))
        assertEquals("only the classified finding gets the fields", 1, Regex("\"cvssv3\"").findAll(dojo).count())

        assertTrue(FindingsExporter.toMarkdown(report).contains("**Classification:** CVSS 9.8 (Critical)"))
        assertTrue(FindingsExporter.toHtml(report).contains("CWE-319: Cleartext Transmission of Sensitive Information"))
    }

    // ---- UDP probes ----------------------------------------------------------------------

    private fun probe(port: Int) = UdpProbeCatalog.probes.single { it.port == port }
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun udpProbePayloadsAreWellFormed() {
        assertEquals(listOf(53, 69, 123, 137, 161, 623, 1900, 5353, 5683), UdpProbeCatalog.ports)
        // BER: the outer SEQUENCE length must cover exactly the rest of the SNMP message.
        val snmp = probe(161).payload
        assertEquals(0x30, snmp[0].toInt())
        assertEquals(snmp.size - 2, snmp[1].toInt())
        assertEquals(48, probe(123).payload.size)
        assertEquals(50, probe(137).payload.size)
        assertTrue(String(probe(1900).payload, Charsets.US_ASCII).startsWith("M-SEARCH * HTTP/1.1\r\n"))
        assertTrue(String(probe(1900).payload, Charsets.US_ASCII).endsWith("\r\n\r\n"))
        assertTrue(UdpProbeCatalog.probes.all { it.payload.size in 12..512 })
    }

    @Test
    fun udpRepliesAreRecognisedAndUnrelatedDatagramsAreNot() {
        // DNS: our id, QR + RA set, rcode REFUSED.
        val dns = probe(53).interpret(bytes(0x52, 0x46, 0x81, 0x85, 0, 1, 0, 0, 0, 0, 0, 0))!!
        assertEquals("REFUSED, recursion available", dns.detail)
        assertNull("informational: no finding", dns.risk)
        assertNull("wrong transaction id", probe(53).interpret(bytes(0x00, 0x01, 0x81, 0x80, 0, 1, 0, 0, 0, 0, 0, 0)))
        assertNull("a query, not a response", probe(53).interpret(bytes(0x52, 0x46, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0)))

        // TFTP: error 1 "File not found".
        val tftp = probe(69).interpret(bytes(0, 5, 0, 1) + "File not found".toByteArray() + bytes(0))!!
        assertEquals("Error 1: File not found", tftp.detail)
        assertEquals(RiskLevel.MEDIUM, tftp.risk)
        assertNull(probe(69).interpret(bytes(0, 4, 0, 0)))

        // NTP: server mode, version 4, stratum 2.
        val ntp = probe(123).interpret(ByteArray(48).also { it[0] = 0x24; it[1] = 2 })!!
        assertEquals("Version 4, stratum 2", ntp.detail)
        assertNull("client-mode echo", probe(123).interpret(ByteArray(48).also { it[0] = 0x23 }))
        assertNull("truncated", probe(123).interpret(ByteArray(20).also { it[0] = 0x24 }))

        // SNMP: GetResponse carrying sysDescr.0 = "Linux router 5.10".
        val descr = "Linux router 5.10".toByteArray()
        val oid = bytes(0x06, 0x08, 0x2B, 0x06, 0x01, 0x02, 0x01, 0x01, 0x01, 0x00)
        val snmpReply = bytes(0x30, 0x40, 0x02, 0x01, 0x00, 0x04, 0x06) + "public".toByteArray() +
            bytes(0xA2, 0x30, 0x02, 0x04, 0x52, 0x46, 0x52, 0x46, 0x02, 0x01, 0x00, 0x02, 0x01, 0x00, 0x30, 0x22, 0x30, 0x20) +
            oid + bytes(0x04, descr.size) + descr
        val snmp = probe(161).interpret(snmpReply)!!
        assertEquals("Linux router 5.10", snmp.detail)
        assertEquals(RiskLevel.HIGH, snmp.risk)
        assertNull("no GetResponse PDU", probe(161).interpret(ByteArray(40).also { it[0] = 0x30 }))

        // IPMI: ASF pong with the IPMI-supported bit.
        val pong = ByteArray(28).also { it[0] = 0x06; it[2] = 0xFF.toByte(); it[3] = 0x06; it[8] = 0x40; it[20] = 0x81.toByte() }
        assertEquals("ASF presence pong, IPMI supported", probe(623).interpret(pong)!!.detail)
        assertNull("our own ping echoed back", probe(623).interpret(probe(623).payload))

        // SSDP.
        val ssdp = probe(1900).interpret("HTTP/1.1 200 OK\r\nSERVER: Linux/5.4 UPnP/1.0 MiniUPnPd/2.2\r\nST: upnp:rootdevice\r\n\r\n".toByteArray())!!
        assertEquals("Linux/5.4 UPnP/1.0 MiniUPnPd/2.2", ssdp.detail)
        assertNull(probe(1900).interpret("NOTIFY * HTTP/1.1\r\n\r\n".toByteArray()))

        // mDNS response with 3 answers; CoAP 2.05 Content with a payload.
        assertEquals("3 service types advertised", probe(5353).interpret(bytes(0, 0, 0x84, 0, 0, 0, 0, 3, 0, 0, 0, 0))!!.detail)
        val coap = probe(5683).interpret(bytes(0x60, 0x45, 0x52, 0x46, 0xFF) + "</sensors>".toByteArray())!!
        assertEquals("Response 2.05: </sensors>", coap.detail)
        assertNull("message id of someone else's exchange", probe(5683).interpret(bytes(0x60, 0x45, 0x00, 0x01)))

        // NetBIOS node status with one name.
        val nb = ByteArray(57 + 18).also {
            it[0] = 0x52; it[1] = 0x46; it[2] = 0x84.toByte(); it[56] = 1
            "FILESERVER".toByteArray().copyInto(it, 57)
            for (i in 67 until 72) it[i] = ' '.code.toByte()
        }
        assertEquals("Names: FILESERVER", probe(137).interpret(nb)!!.detail)
    }

    @Test
    fun onlyRiskyUdpServicesBecomeFindings() {
        val services = listOf(
            UdpService(123, "NTP", "Version 4, stratum 2"),
            UdpService(161, "SNMP", "Linux router", RiskLevel.HIGH, "Answers \"public\".", "Change it.")
        )
        val finding = FindingAdapters.udpServices("10.0.0.1", services).single()
        assertEquals("SNMP exposed (161/udp)", finding.title)
        assertEquals(FindingTools.PORT_SCANNER, finding.tool)
        assertEquals(RiskLevel.HIGH, finding.severity)
        assertTrue(finding.detail.contains("Reply: Linux router"))
        assertEquals("Change it.", finding.remediation)
    }

    // ---- Audit Mode additions ------------------------------------------------------------

    @Test
    fun newPassiveChecksRunInPassiveModeAndThePresetsUseThem() {
        val passiveChecks = setOf(AuditCheck.GATEWAY, AuditCheck.BLUETOOTH, AuditCheck.CELLULAR)
        val plan = AuditPlanner.plan(AuditConfig(AuditPreset.PASSIVE.checks), passiveMode = true)
        assertTrue(plan.all { it.skipReason == null })
        assertTrue(plan.map { it.check }.containsAll(passiveChecks))
        assertTrue(AuditPreset.PASSIVE.checks.none { it.active })
        assertTrue(AuditPreset.SURROUNDINGS.checks.none { it.active || it.needsHosts })
        assertTrue(AuditCheck.GATEWAY in AuditPreset.QUICK_POSTURE.checks)
        // Passive checks come before anything that scans hosts.
        assertTrue(passiveChecks.all { it.ordinal < AuditCheck.DISCOVERY.ordinal })
        assertEquals(AuditCheck.entries.size, AuditCheck.entries.map { it.name }.toSet().size)
    }

    @Test
    fun trackersAreGroupedPerTypeNotPerRotatingAddress() {
        fun tag(address: String, rssi: Int, category: BleCategory) =
            BleDevice(name = null, address = address, rssi = rssi, serviceUuids = emptyList(), category = category)
        val drafts = FindingAdapters.bleTrackers(
            listOf(
                tag("AA:AA:AA:AA:AA:01", -70, BleCategory.APPLE_FIND_MY),
                tag("AA:AA:AA:AA:AA:02", -50, BleCategory.APPLE_FIND_MY),
                tag("BB:BB:BB:BB:BB:01", -60, BleCategory.TILE),
                tag("CC:CC:CC:CC:CC:01", -40, BleCategory.AUDIO)
            )
        )
        assertEquals(setOf("Apple Find My / AirTag nearby", "Tile tracker nearby"), drafts.map { it.title }.toSet())
        assertTrue(drafts.all { it.severity == RiskLevel.LOW && it.target == "Bluetooth surroundings" })
        val apple = drafts.first { it.title.startsWith("Apple") }
        assertTrue("strongest first", apple.detail.indexOf(":02") < apple.detail.indexOf(":01"))
        assertTrue(FindingAdapters.bleTrackers(emptyList()).isEmpty())
    }

    @Test
    fun htmlAuditReportEscapesToolOutput() {
        val state = AuditRunState(
            config = AuditConfig(setOf(AuditCheck.PORTS)),
            steps = listOf(
                AuditStepState(
                    AuditCheck.PORTS, AuditStepStatus.DONE, summary = "1 open port <b>",
                    findings = listOf(FindingDraft(FindingTools.PORT_SCANNER, "10.0.0.5", RiskLevel.HIGH, "Banner <script>alert(1)</script>", "x & y"))
                ),
                AuditStepState(AuditCheck.SNMP, AuditStepStatus.CANCELLED, summary = "Cancelled")
            ),
            startedAt = 0L, finishedAt = 65_000L, projectName = "ACME \"HQ\""
        )
        val html = AuditReportBuilder.html(state, "9.9")
        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
        assertTrue(html.contains("x &amp; y"))
        assertTrue(html.contains("ACME &quot;HQ&quot;"))
        assertTrue(html.contains("class=\"grade C\""))
        assertTrue(html.contains("Incomplete: SNMP default communities"))
        assertTrue(html.trimEnd().endsWith("</html>"))
    }

    // ---- Favorites migration -------------------------------------------------------------

    @Test
    fun favoritesMigrateFromNamesToIds() {
        assertEquals(
            setOf("network_monitor", "shodan", "logs_pcap"),
            FavoriteToolsMigration.namesToIds(setOf("DHCP Monitor", "Cloud Recon (Shodan)", "Packet Capture Logs", "A Tool That Was Removed"))
        )
        // Running it again on already-migrated data keeps the ids.
        assertEquals(setOf("shodan", "ping"), FavoriteToolsMigration.namesToIds(setOf("shodan", "ping")))
        assertNotNull(FavoriteToolsMigration.targetIds.firstOrNull())
        assertEquals("every old name maps to a distinct tool", 64, FavoriteToolsMigration.targetIds.toSet().size)
    }
}
