package com.fearmikey.rf_reapr.ui.findings

import com.fearmikey.rf_reapr.domain.model.Finding
import com.fearmikey.rf_reapr.domain.model.FindingTools
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FindingRetestTest {

    private fun finding(tool: String, target: String, detail: String = "") = Finding(
        projectId = null, fingerprint = "fp", tool = tool, target = target,
        severity = RiskLevel.MEDIUM, title = "t", detail = detail, firstSeen = 0, lastSeen = 0
    )

    @Test
    fun hostToolsPrefillTheTarget() {
        assertEquals(RetestTarget("port_scanner", "192.168.1.10"), FindingRetest.forFinding(finding(FindingTools.PORT_SCANNER, "192.168.1.10")))
        assertEquals(RetestTarget("port_scanner", "nas.lan"), FindingRetest.forFinding(finding(FindingTools.NMAP, " nas.lan ")))
        assertEquals(RetestTarget("tls_scanner", "example.com:8443"), FindingRetest.forFinding(finding(FindingTools.TLS, "example.com:8443")))
        assertEquals(RetestTarget("snmp_browser", "10.0.0.1"), FindingRetest.forFinding(finding(FindingTools.SNMP, "10.0.0.1")))
        assertEquals(RetestTarget("threat_intel", "8.8.8.8"), FindingRetest.forFinding(finding(FindingTools.THREAT_INTEL, "8.8.8.8")))
    }

    @Test
    fun websiteFindingsReuseTheObservedUrl() {
        val observed = finding(FindingTools.WEB, "example.com", "Observed at http://example.com:8080/login (HTTP 200).")
        assertEquals(RetestTarget("website_inspector", "http://example.com:8080/login"), FindingRetest.forFinding(observed))
        assertEquals(RetestTarget("website_inspector", "https://example.com"), FindingRetest.forFinding(finding(FindingTools.WEB, "example.com")))
    }

    @Test
    fun descriptiveTargetsOpenTheToolWithoutPrefill() {
        // "LAN gateway", "Device DNS resolver", "BLE aa:bb (Name)" are labels, not hosts.
        assertEquals(RetestTarget("upnp_auditor"), FindingRetest.forFinding(finding(FindingTools.UPNP, "LAN gateway")))
        assertEquals(RetestTarget("dns_auditor"), FindingRetest.forFinding(finding(FindingTools.DNS_AUDIT, "Device DNS resolver")))
        assertEquals(RetestTarget("bluetooth_finder"), FindingRetest.forFinding(finding(FindingTools.BLE, "BLE AA:BB:CC:DD:EE:FF (Tag)")))
        assertEquals(RetestTarget("port_scanner", null), FindingRetest.forFinding(finding(FindingTools.PORT_SCANNER, "two words")))
    }

    @Test
    fun manualAndUnknownFindingsHaveNoTool() {
        assertNull(FindingRetest.forFinding(finding(FindingTools.MANUAL, "anything")))
        assertNull(FindingRetest.forFinding(finding("Some future tool", "x")))
    }

    @Test
    fun everyKnownToolMapsToACatalogEntry() {
        val tools = listOf(
            FindingTools.PORT_SCANNER, FindingTools.UPNP, FindingTools.SNMP, FindingTools.TLS, FindingTools.DNS_AUDIT,
            FindingTools.NFC, FindingTools.ARP, FindingTools.USB, FindingTools.CELLULAR, FindingTools.WIFI,
            FindingTools.BLE, FindingTools.CAPTIVE_PORTAL, FindingTools.NETWORK_MONITOR, FindingTools.WEB,
            FindingTools.SUBDOMAIN, FindingTools.NMAP, FindingTools.SHODAN, FindingTools.THREAT_INTEL,
            FindingTools.BREACH, FindingTools.CLOUD
        )
        tools.forEach { tool ->
            val retest = FindingRetest.forFinding(finding(tool, "target"))
            assertNotNull("no tool for $tool", retest?.tool)
        }
    }

    @Test
    fun routesWithoutTargetUseTheCatalogRoute() {
        assertEquals("upnp_auditor", FindingRetest.route(RetestTarget("upnp_auditor")))
        assertEquals("port_scanner?ip=10.0.0.5", FindingRetest.route(RetestTarget("port_scanner", "10.0.0.5")))
        assertNull(FindingRetest.route(RetestTarget("no_such_tool")))
    }
}
