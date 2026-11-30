package com.fearmikey.rf_reapr.ui.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object MainMenu : Screen("main_menu")
    data object PortScanner : Screen("port_scanner?ip={ip}") {
        fun createRoute(ip: String? = null) = if (ip != null) "port_scanner?ip=$ip" else "port_scanner"
    }
    data object TopologyMap : Screen("network_discovery")
    data object BluetoothProximityFinder : Screen("bluetooth_proximity_finder")
    data object WifiFingerprinter : Screen("wifi_fingerprinter")
    data object NfcScanner : Screen("nfc_scanner")
    data object Settings : Screen("settings")
    data object ApiKeys : Screen("api_keys?highlight={highlight}") {
        fun createRoute(highlight: String? = null) = if (highlight != null) "api_keys?highlight=$highlight" else "api_keys"
    }
    data object DhcpMonitor : Screen("dhcp_monitor")
    data object WebsiteInspector : Screen("website_inspector?target={target}") {
        fun createRoute(target: String? = null) = withTarget("website_inspector", target)
    }
    data object SubdomainFinder : Screen("subdomain_finder?target={target}") {
        fun createRoute(target: String? = null) = withTarget("subdomain_finder", target)
    }
    data object TlsCipherScanner : Screen("tls_cipher_scanner?target={target}") {
        fun createRoute(target: String? = null) = withTarget("tls_cipher_scanner", target)
    }
    data object CloudAssetScanner : Screen("cloud_asset_scanner?domain={domain}") {
        fun createRoute(domain: String? = null) = if (domain != null) "cloud_asset_scanner?domain=$domain" else "cloud_asset_scanner"
    }
    data object HibpChecker : Screen("hibp_checker")
    data object ShodanScanner : Screen("shodan_scanner")
    data object GoogleDorks : Screen("google_dorks")
    data object UsernameOsint : Screen("username_osint")
    data object ThreatIntel : Screen("threat_intel?ip={ip}") {
        fun createRoute(ip: String? = null) = if (ip != null) "threat_intel?ip=$ip" else "threat_intel"
    }
    data object PingTool : Screen("ping_tool?host={host}") {
        fun createRoute(host: String? = null) = if (host != null) "ping_tool?host=${android.net.Uri.encode(host)}" else "ping_tool"
    }
    
    // New Physical Access & Wireless Tools
    data object HidInjector : Screen("hid_injector")
    data object HidAssets : Screen("hid_assets")
    data object EvidenceCapture : Screen("evidence_capture")
    data object EvidenceGallery : Screen("evidence_gallery")
    data object RecycleBin : Screen("recycle_bin")
    data object Magnetometer : Screen("magnetometer")

    // New Network Monitoring Tools
    data object SubnetCalculator : Screen("subnet_calculator")
    data object MacLookup : Screen("mac_lookup")
    data object DnsQuery : Screen("dns_query")
    data object WolInjector : Screen("wol_injector")
    data object CaptivePortalDetector : Screen("captive_portal_detector")
    data object HashCalculator : Screen("hash_calculator")
    data object CertDecoder : Screen("cert_decoder")
    data object ReverseShellCheatsheet : Screen("reverse_shell_cheatsheet")
    data object ExifInspector : Screen("exif_inspector")
    data object PayloadEncoder : Screen("payload_encoder")
    data object PhoneOsint : Screen("phone_osint")
    data object UsbOtgAuditor : Screen("usb_otg_auditor")
    data object CellularRecon : Screen("cellular_recon")
    data object WpsPinCalculator : Screen("wps_pin_calculator")

    data object SnmpBrowser : Screen("snmp_browser?target={target}") {
        fun createRoute(target: String? = null) = withTarget("snmp_browser", target)
    }
    data object ServiceDiscovery : Screen("service_discovery")
    data object DnsAuditor : Screen("dns_auditor")
    data object Traceroute : Screen("traceroute?target={target}") {
        fun createRoute(target: String? = null) = withTarget("traceroute", target)
    }
    data object ArpDetector : Screen("arp_detector")
    data object UpnpAuditor : Screen("upnp_auditor")
    data object SdrController : Screen("sdr_controller")
    data object IperfTester : Screen("iperf_tester")
    data object PacketCapture : Screen("packet_capture")

    data object ComplianceChecklists : Screen("compliance_checklists")
    data object AuditChecklist : Screen("audit_checklist/{frameworkId}") {
        fun createRoute(frameworkId: String) = "audit_checklist/$frameworkId"
    }
    data object ReportBuilder : Screen("report_builder?autoGenerate={autoGenerate}&startTime={startTime}") {
        fun createRoute(autoGenerate: Boolean = false, startTime: Long? = null) = 
            "report_builder?autoGenerate=$autoGenerate" + (if (startTime != null) "&startTime=$startTime" else "")
    }
    data object PermissionExplanation : Screen("permission_explanation")

    // Engagement / findings / data safety
    data object Engagement : Screen("engagement")
    data object Findings : Screen("findings")
    data object Backup : Screen("backup")
    data object AuditMode : Screen("audit_mode")
    data object AuditHistory : Screen("audit_history")
    data object Timeline : Screen("timeline")
    data object KnownDevices : Screen("known_devices")

    // Survey tools
    data object GeoSurvey : Screen("geo_survey")
    data object SiteSurvey : Screen("site_survey")
    data object GattInspector : Screen("gatt_inspector/{address}?name={name}") {
        fun createRoute(address: String, name: String? = null) =
            "gatt_inspector/${android.net.Uri.encode(address)}" + (if (name.isNullOrBlank()) "" else "?name=${android.net.Uri.encode(name)}")
    }

    // Log Screens
    data object ScanLogs : Screen("logs")
    data object WifiLogs : Screen("logs/wifi")
    data object BleLogs : Screen("logs/ble")
    data object PortLogs : Screen("logs/port")
    data object WebLogs : Screen("logs/web")
    data object PingLogs : Screen("logs/ping")
    data object IperfLogs : Screen("logs/iperf")
    data object TopologyLogs : Screen("logs/network_discovery")
    data object SnmpLogs : Screen("logs/snmp")
    data object PacketCaptureLogs : Screen("logs/pcap")
    data object AuditLogs : Screen("logs/audit")

    companion object {
        /** Builds `base?target=<encoded>` (or just `base`) for tools that accept a prefilled target. */
        fun withTarget(base: String, target: String?): String =
            if (target.isNullOrBlank()) base else "$base?target=${android.net.Uri.encode(target)}"
    }
}
