package com.fearmikey.rf_reapr.ui.findings

import com.fearmikey.rf_reapr.domain.model.Finding
import com.fearmikey.rf_reapr.domain.model.FindingTools
import com.fearmikey.rf_reapr.ui.menu.ToolCatalog
import com.fearmikey.rf_reapr.ui.menu.ToolkitTool
import com.fearmikey.rf_reapr.ui.navigation.Screen

/**
 * Where a finding can be checked again: a main-menu tool ([ToolkitTool.id]) and, for tools
 * that accept one, the target to prefill.
 */
data class RetestTarget(val toolId: String, val target: String? = null) {
    val tool: ToolkitTool? get() = ToolCatalog.tools.firstOrNull { it.id == toolId }
}

object FindingRetest {

    private val hostLike = Regex("^[A-Za-z0-9._:\\-\\[\\]]+$")
    private val observedUrl = Regex("Observed at (https?://\\S+?)\\s*\\(HTTP")

    /** The tool that produced [finding] (null for manual findings and unknown tools). */
    fun forFinding(finding: Finding): RetestTarget? {
        val target = finding.target.trim()
        val host = target.takeIf { it.matches(hostLike) }
        return when (finding.tool) {
            FindingTools.PORT_SCANNER, FindingTools.NMAP -> RetestTarget("port_scanner", host)
            FindingTools.TLS -> RetestTarget("tls_scanner", host)
            FindingTools.SNMP -> RetestTarget("snmp_browser", host)
            FindingTools.WEB -> RetestTarget(
                "website_inspector",
                observedUrl.find(finding.detail)?.groupValues?.get(1) ?: host?.let { "https://$it" }
            )
            FindingTools.THREAT_INTEL -> RetestTarget("threat_intel", host)
            FindingTools.SHODAN -> RetestTarget("shodan")
            FindingTools.SUBDOMAIN -> RetestTarget("subdomain_finder")
            FindingTools.CLOUD -> RetestTarget("cloud_assets")
            FindingTools.UPNP -> RetestTarget("upnp_auditor")
            FindingTools.DNS_AUDIT -> RetestTarget("dns_auditor")
            FindingTools.ARP -> RetestTarget("arp_detector")
            FindingTools.WIFI -> RetestTarget("wifi_analyzer")
            FindingTools.BLE -> RetestTarget("bluetooth_finder")
            FindingTools.CELLULAR -> RetestTarget("cellular_recon")
            FindingTools.CAPTIVE_PORTAL -> RetestTarget("captive_portal")
            FindingTools.NETWORK_MONITOR -> RetestTarget("network_monitor")
            FindingTools.NFC -> RetestTarget("nfc_scanner")
            FindingTools.USB -> RetestTarget("usb_otg")
            FindingTools.BREACH -> RetestTarget("hibp")
            else -> null
        }?.takeIf { it.tool != null }
    }

    /** Navigation route for [retest], with the target prefilled where the tool supports it. */
    fun route(retest: RetestTarget): String? {
        val target = retest.target
        if (target != null) {
            when (retest.toolId) {
                "port_scanner" -> return Screen.PortScanner.createRoute(target)
                "tls_scanner" -> return Screen.TlsCipherScanner.createRoute(target)
                "snmp_browser" -> return Screen.SnmpBrowser.createRoute(target)
                "website_inspector" -> return Screen.WebsiteInspector.createRoute(target)
                "threat_intel" -> return Screen.ThreatIntel.createRoute(target)
            }
        }
        return retest.tool?.route
    }
}
