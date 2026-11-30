package com.fearmikey.rf_reapr.ui.menu

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.ui.navigation.Screen
import com.fearmikey.rf_reapr.ui.theme.*

/** Main menu categories, in display order. Keep each one short (about 7 tools max). */
enum class ToolCategory(@StringRes val titleRes: Int, val icon: ImageVector, val tint: Color) {
    DISCOVERY(R.string.category_discovery, Icons.Default.Radar, NetworkGreen),
    NETWORK_AUDIT(R.string.category_network_audit, Icons.Default.Security, NetworkGreen),
    NETWORK_DIAG(R.string.category_network_diag, Icons.Default.Build, NetworkGreen),
    WIRELESS(R.string.category_wireless, Icons.Default.Wifi, WifiOrange),
    PHYSICAL(R.string.category_physical, Icons.Default.Nfc, NfcPurple),
    WEB(R.string.category_web, Icons.Default.Language, WebGold),
    OSINT(R.string.category_osint, Icons.Default.PersonSearch, WebGold),
    UTILITIES(R.string.category_utilities, Icons.Default.Handyman, SecurityBlue),
    REPORTING(R.string.category_reporting, Icons.AutoMirrored.Filled.Assignment, ComplianceGold),
    DATA(R.string.category_data, Icons.Default.Storage, LogGrey)
}

data class ToolkitTool(
    /**
     * Stable identifier: favorites are stored by id and lists use it as their key. Never
     * change or reuse one (renaming a tool only changes its string resources).
     */
    val id: String,
    @StringRes val nameRes: Int,
    @StringRes val descriptionRes: Int,
    val icon: ImageVector,
    val route: String,
    val category: ToolCategory,
    val tint: Color? = null,
    val isAggressive: Boolean = false,
    val requiresApiKey: Boolean = false,
    /**
     * Extra search terms that aren't in the name or description: synonyms, jargon and
     * former names. Not translated, so English terms find the tool in every language.
     */
    val keywords: String = ""
) {
    fun matches(query: String, resources: Resources): Boolean =
        resources.getString(nameRes).contains(query, ignoreCase = true) ||
            resources.getString(descriptionRes).contains(query, ignoreCase = true) ||
            keywords.contains(query, ignoreCase = true) ||
            resources.getString(category.titleRes).contains(query, ignoreCase = true)
}

/** Every main-menu entry. Tool ids must be unique (checked by ToolCatalogTest). */
object ToolCatalog {

    val tools: List<ToolkitTool> = listOf(
        // Discovery & Monitoring
        ToolkitTool(
            "network_discovery", R.string.tool_network_discovery_name, R.string.tool_network_discovery_desc,
            Icons.Default.Hub, Screen.TopologyMap.route, ToolCategory.DISCOVERY,
            isAggressive = true, keywords = "topology map lan hosts"
        ),
        ToolkitTool(
            "service_discovery", R.string.tool_service_discovery_name, R.string.tool_service_discovery_desc,
            Icons.Default.SettingsRemote, Screen.ServiceDiscovery.route, ToolCategory.DISCOVERY,
            isAggressive = true, keywords = "mdns bonjour zeroconf dns-sd"
        ),
        ToolkitTool(
            "network_monitor", R.string.tool_network_monitor_name, R.string.tool_network_monitor_desc,
            Icons.Default.MonitorHeart, Screen.DhcpMonitor.route, ToolCategory.DISCOVERY,
            isAggressive = true, keywords = "dhcp monitor rogue device new hardware"
        ),
        ToolkitTool(
            "arp_detector", R.string.tool_arp_detector_name, R.string.tool_arp_detector_desc,
            Icons.Default.Policy, Screen.ArpDetector.route, ToolCategory.DISCOVERY,
            keywords = "intrusion detection ids mitm"
        ),
        ToolkitTool(
            "known_devices", R.string.tool_known_devices_name, R.string.tool_known_devices_desc,
            Icons.Default.VerifiedUser, Screen.KnownDevices.route, ToolCategory.DISCOVERY,
            keywords = "allowlist whitelist rogue device inventory asset intrusion detection"
        ),

        // Network Auditing
        ToolkitTool(
            "port_scanner", R.string.tool_port_scanner_name, R.string.tool_port_scanner_desc,
            Icons.Default.Search, Screen.PortScanner.route, ToolCategory.NETWORK_AUDIT,
            isAggressive = true, keywords = "tcp udp nmap banner"
        ),
        ToolkitTool(
            "upnp_auditor", R.string.tool_upnp_auditor_name, R.string.tool_upnp_auditor_desc,
            Icons.Default.Router, Screen.UpnpAuditor.route, ToolCategory.NETWORK_AUDIT,
            isAggressive = true, keywords = "igd ssdp port forwarding"
        ),
        ToolkitTool(
            "dns_auditor", R.string.tool_dns_auditor_name, R.string.tool_dns_auditor_desc,
            Icons.Default.LockPerson, Screen.DnsAuditor.route, ToolCategory.NETWORK_AUDIT,
            isAggressive = true, keywords = "dnssec rebinding hijack"
        ),
        ToolkitTool(
            "captive_portal", R.string.tool_captive_portal_name, R.string.tool_captive_portal_desc,
            Icons.Default.Sensors, Screen.CaptivePortalDetector.route, ToolCategory.NETWORK_AUDIT
        ),
        ToolkitTool(
            "snmp_browser", R.string.tool_snmp_browser_name, R.string.tool_snmp_browser_desc,
            Icons.Default.AccountTree, Screen.SnmpBrowser.route, ToolCategory.NETWORK_AUDIT,
            isAggressive = true, keywords = "mib community walk"
        ),

        // Network Diagnostics
        ToolkitTool(
            "ping", R.string.tool_ping_name, R.string.tool_ping_desc,
            Icons.Default.NetworkCheck, Screen.PingTool.route, ToolCategory.NETWORK_DIAG,
            isAggressive = true
        ),
        ToolkitTool(
            "traceroute", R.string.tool_traceroute_name, R.string.tool_traceroute_desc,
            Icons.Default.Route, Screen.Traceroute.route, ToolCategory.NETWORK_DIAG,
            isAggressive = true
        ),
        ToolkitTool(
            "iperf", R.string.tool_iperf_name, R.string.tool_iperf_desc,
            Icons.Default.NetworkPing, Screen.IperfTester.route, ToolCategory.NETWORK_DIAG,
            isAggressive = true, keywords = "speed bandwidth throughput"
        ),
        ToolkitTool(
            "packet_capture", R.string.tool_packet_capture_name, R.string.tool_packet_capture_desc,
            Icons.Default.Waves, Screen.PacketCapture.route, ToolCategory.NETWORK_DIAG,
            isAggressive = true, keywords = "pcap sniffer wireshark tcpdump"
        ),
        ToolkitTool(
            "dns_query", R.string.tool_dns_query_name, R.string.tool_dns_query_desc,
            Icons.Default.Dns, Screen.DnsQuery.route, ToolCategory.NETWORK_DIAG,
            keywords = "dig nslookup spf dmarc"
        ),
        ToolkitTool(
            "wake_on_lan", R.string.tool_wake_on_lan_name, R.string.tool_wake_on_lan_desc,
            Icons.Default.PowerSettingsNew, Screen.WolInjector.route, ToolCategory.NETWORK_DIAG,
            keywords = "wol magic packet"
        ),

        // Wireless & RF
        ToolkitTool(
            "wifi_analyzer", R.string.tool_wifi_analyzer_name, R.string.tool_wifi_analyzer_desc,
            Icons.Default.Wifi, Screen.WifiFingerprinter.route, ToolCategory.WIRELESS, WifiOrange,
            keywords = "wi-fi wlan channels evil twin fingerprinter"
        ),
        ToolkitTool(
            "site_survey", R.string.tool_site_survey_name, R.string.tool_site_survey_desc,
            Icons.Default.Map, Screen.SiteSurvey.route, ToolCategory.WIRELESS, WifiOrange,
            keywords = "heatmap coverage floorplan signal strength dead zone"
        ),
        ToolkitTool(
            "geo_survey", R.string.tool_geo_survey_name, R.string.tool_geo_survey_desc,
            Icons.Default.MyLocation, Screen.GeoSurvey.route, ToolCategory.WIRELESS, WifiOrange,
            keywords = "wardriving wardrive warwalking wigle gps map location"
        ),
        ToolkitTool(
            "wps_pin", R.string.tool_wps_pin_name, R.string.tool_wps_pin_desc,
            Icons.Default.Password, Screen.WpsPinCalculator.route, ToolCategory.WIRELESS, WifiOrange,
            isAggressive = true
        ),
        ToolkitTool(
            "bluetooth_finder", R.string.tool_bluetooth_finder_name, R.string.tool_bluetooth_finder_desc,
            Icons.Default.Bluetooth, Screen.BluetoothProximityFinder.route, ToolCategory.WIRELESS, BluetoothBlue,
            keywords = "ble gatt tracker airtag"
        ),
        ToolkitTool(
            "cellular_recon", R.string.tool_cellular_recon_name, R.string.tool_cellular_recon_desc,
            Icons.Default.CellTower, Screen.CellularRecon.route, ToolCategory.WIRELESS, NetworkGreen,
            keywords = "imsi catcher stingray lte 5g nr"
        ),
        ToolkitTool(
            "sdr", R.string.tool_sdr_name, R.string.tool_sdr_desc,
            Icons.Default.GraphicEq, Screen.SdrController.route, ToolCategory.WIRELESS, NetworkGreen,
            keywords = "rtl-sdr radio waterfall spectrum"
        ),

        // Physical Access
        ToolkitTool(
            "nfc_scanner", R.string.tool_nfc_scanner_name, R.string.tool_nfc_scanner_desc,
            Icons.Default.Nfc, Screen.NfcScanner.route, ToolCategory.PHYSICAL, NfcPurple,
            keywords = "rfid mifare badge"
        ),
        ToolkitTool(
            "hid_injector", R.string.tool_hid_injector_name, R.string.tool_hid_injector_desc,
            Icons.Default.Keyboard, Screen.HidInjector.route, ToolCategory.PHYSICAL,
            isAggressive = true, keywords = "ducky rubber ducky keystroke badusb"
        ),
        ToolkitTool(
            "usb_otg", R.string.tool_usb_otg_name, R.string.tool_usb_otg_desc,
            Icons.Default.Usb, Screen.UsbOtgAuditor.route, ToolCategory.PHYSICAL, NfcPurple
        ),
        ToolkitTool(
            "magnetometer", R.string.tool_magnetometer_name, R.string.tool_magnetometer_desc,
            Icons.Default.Explore, Screen.Magnetometer.route, ToolCategory.PHYSICAL,
            keywords = "bug sweep emf"
        ),
        ToolkitTool(
            "evidence_capture", R.string.tool_evidence_capture_name, R.string.tool_evidence_capture_desc,
            Icons.Default.CameraAlt, Screen.EvidenceCapture.route, ToolCategory.PHYSICAL,
            keywords = "photo camera gallery"
        ),

        // Web & TLS
        ToolkitTool(
            "website_inspector", R.string.tool_website_inspector_name, R.string.tool_website_inspector_desc,
            Icons.Default.Language, Screen.WebsiteInspector.route, ToolCategory.WEB,
            isAggressive = true, keywords = "security headers cookies cors whois"
        ),
        ToolkitTool(
            "subdomain_finder", R.string.tool_subdomain_finder_name, R.string.tool_subdomain_finder_desc,
            Icons.Default.Schema, Screen.SubdomainFinder.route, ToolCategory.WEB,
            isAggressive = true, keywords = "takeover cname"
        ),
        ToolkitTool(
            "tls_scanner", R.string.tool_tls_scanner_name, R.string.tool_tls_scanner_desc,
            Icons.Default.Lock, Screen.TlsCipherScanner.route, ToolCategory.WEB,
            isAggressive = true, keywords = "ssl https certificate"
        ),
        ToolkitTool(
            "cloud_assets", R.string.tool_cloud_assets_name, R.string.tool_cloud_assets_desc,
            Icons.Default.Cloud, Screen.CloudAssetScanner.route, ToolCategory.WEB,
            isAggressive = true, keywords = "bucket s3 gcs azure blob"
        ),
        ToolkitTool(
            "cert_decoder", R.string.tool_cert_decoder_name, R.string.tool_cert_decoder_desc,
            Icons.Default.VpnKey, Screen.CertDecoder.route, ToolCategory.WEB,
            keywords = "x509 pem ssl"
        ),

        // OSINT
        ToolkitTool(
            "shodan", R.string.tool_shodan_name, R.string.tool_shodan_desc,
            Icons.Default.Public, Screen.ShodanScanner.route, ToolCategory.OSINT,
            isAggressive = true, requiresApiKey = false, keywords = "cloud recon internetdb iot exposed"
        ),
        ToolkitTool(
            "threat_intel", R.string.tool_threat_intel_name, R.string.tool_threat_intel_desc,
            Icons.Default.Security, Screen.ThreatIntel.createRoute(), ToolCategory.OSINT,
            requiresApiKey = true, keywords = "reputation blacklist"
        ),
        ToolkitTool(
            "hibp", R.string.tool_hibp_name, R.string.tool_hibp_desc,
            Icons.Default.PrivacyTip, Screen.HibpChecker.route, ToolCategory.OSINT,
            requiresApiKey = true, keywords = "breach pwned password leak hibp"
        ),
        ToolkitTool(
            "google_dorks", R.string.tool_google_dorks_name, R.string.tool_google_dorks_desc,
            Icons.Default.TravelExplore, Screen.GoogleDorks.route, ToolCategory.OSINT
        ),
        ToolkitTool(
            "username_osint", R.string.tool_username_osint_name, R.string.tool_username_osint_desc,
            Icons.Default.Person, Screen.UsernameOsint.route, ToolCategory.OSINT,
            keywords = "sherlock account handle"
        ),
        ToolkitTool(
            "phone_osint", R.string.tool_phone_osint_name, R.string.tool_phone_osint_desc,
            Icons.Default.Phone, Screen.PhoneOsint.route, ToolCategory.OSINT
        ),
        ToolkitTool(
            "exif_inspector", R.string.tool_exif_inspector_name, R.string.tool_exif_inspector_desc,
            Icons.Default.Image, Screen.ExifInspector.route, ToolCategory.OSINT,
            keywords = "metadata photo gps"
        ),

        // Utilities
        ToolkitTool(
            "subnet_calculator", R.string.tool_subnet_calculator_name, R.string.tool_subnet_calculator_desc,
            Icons.Default.Calculate, Screen.SubnetCalculator.route, ToolCategory.UTILITIES,
            keywords = "netmask ipv4"
        ),
        ToolkitTool(
            "mac_lookup", R.string.tool_mac_lookup_name, R.string.tool_mac_lookup_desc,
            Icons.Default.Memory, Screen.MacLookup.route, ToolCategory.UTILITIES,
            keywords = "vendor manufacturer"
        ),
        ToolkitTool(
            "hash_calculator", R.string.tool_hash_calculator_name, R.string.tool_hash_calculator_desc,
            Icons.Default.EnhancedEncryption, Screen.HashCalculator.route, ToolCategory.UTILITIES,
            keywords = "checksum digest"
        ),
        ToolkitTool(
            "payload_encoder", R.string.tool_payload_encoder_name, R.string.tool_payload_encoder_desc,
            Icons.Default.Code, Screen.PayloadEncoder.route, ToolCategory.UTILITIES,
            keywords = "decode token"
        ),
        ToolkitTool(
            "reverse_shells", R.string.tool_reverse_shells_name, R.string.tool_reverse_shells_desc,
            Icons.Default.Terminal, Screen.ReverseShellCheatsheet.route, ToolCategory.UTILITIES,
            isAggressive = true, keywords = "listener netcat"
        ),

        // Engagement & Reporting
        ToolkitTool(
            "engagement", R.string.tool_engagement_name, R.string.tool_engagement_desc,
            Icons.Default.Workspaces, Screen.Engagement.route, ToolCategory.REPORTING,
            keywords = "project client nmap import"
        ),
        ToolkitTool(
            "findings", R.string.tool_findings_name, R.string.tool_findings_desc,
            Icons.Default.BugReport, Screen.Findings.route, ToolCategory.REPORTING,
            keywords = "issues vulnerabilities triage defectdojo html csv json markdown cvss cwe"
        ),
        ToolkitTool(
            "checklists", R.string.tool_checklists_name, R.string.tool_checklists_desc,
            Icons.Default.Checklist, Screen.ComplianceChecklists.route, ToolCategory.REPORTING,
            keywords = "compliance"
        ),
        ToolkitTool(
            "report_builder", R.string.tool_report_builder_name, R.string.tool_report_builder_desc,
            Icons.Default.Summarize, Screen.ReportBuilder.route, ToolCategory.REPORTING,
            keywords = "pdf docx word"
        ),
        ToolkitTool(
            "audit_history", R.string.tool_audit_history_name, R.string.tool_audit_history_desc,
            Icons.Default.History, Screen.AuditHistory.route, ToolCategory.REPORTING,
            keywords = "retest compare diff grade"
        ),

        // Data & Logs
        ToolkitTool(
            "scan_logs", R.string.tool_scan_logs_name, R.string.tool_scan_logs_desc,
            Icons.AutoMirrored.Filled.List, Screen.ScanLogs.route, ToolCategory.DATA,
            keywords = "export history pcap"
        ),
        ToolkitTool(
            "timeline", R.string.tool_timeline_name, R.string.tool_timeline_desc,
            Icons.Default.Timeline, Screen.Timeline.route, ToolCategory.DATA,
            keywords = "chronology history chain of custody"
        ),
        ToolkitTool(
            "backup", R.string.tool_backup_name, R.string.tool_backup_desc,
            Icons.Default.Backup, Screen.Backup.route, ToolCategory.DATA,
            keywords = "restore export"
        ),
        ToolkitTool(
            "recycle_bin", R.string.tool_recycle_bin_name, R.string.tool_recycle_bin_desc,
            Icons.Default.DeleteSweep, Screen.RecycleBin.route, ToolCategory.DATA,
            keywords = "trash deleted undo"
        )
    )

    /** Per-tool log lists, shown on the Scan Logs screen and in search results. */
    val logs: List<ToolkitTool> = listOf(
        ToolkitTool(
            "logs_audit", R.string.tool_logs_audit_name, R.string.tool_logs_audit_desc,
            Icons.Default.History, Screen.AuditLogs.route, ToolCategory.DATA
        ),
        ToolkitTool(
            "logs_topology", R.string.tool_logs_topology_name, R.string.tool_logs_topology_desc,
            Icons.Default.Hub, Screen.TopologyLogs.route, ToolCategory.DATA, NetworkGreen
        ),
        ToolkitTool(
            "logs_port", R.string.tool_logs_port_name, R.string.tool_logs_port_desc,
            Icons.Default.Search, Screen.PortLogs.route, ToolCategory.DATA, NetworkGreen
        ),
        ToolkitTool(
            "logs_snmp", R.string.tool_logs_snmp_name, R.string.tool_logs_snmp_desc,
            Icons.Default.AccountTree, Screen.SnmpLogs.route, ToolCategory.DATA, NetworkGreen
        ),
        ToolkitTool(
            "logs_ping", R.string.tool_logs_ping_name, R.string.tool_logs_ping_desc,
            Icons.Default.NetworkCheck, Screen.PingLogs.route, ToolCategory.DATA, NetworkGreen
        ),
        ToolkitTool(
            "logs_iperf", R.string.tool_logs_iperf_name, R.string.tool_logs_iperf_desc,
            Icons.Default.NetworkPing, Screen.IperfLogs.route, ToolCategory.DATA, NetworkGreen
        ),
        ToolkitTool(
            "logs_pcap", R.string.tool_logs_pcap_name, R.string.tool_logs_pcap_desc,
            Icons.Default.Waves, Screen.PacketCaptureLogs.route, ToolCategory.DATA, NetworkGreen
        ),
        ToolkitTool(
            "logs_wifi", R.string.tool_logs_wifi_name, R.string.tool_logs_wifi_desc,
            Icons.Default.Wifi, Screen.WifiLogs.route, ToolCategory.DATA, WifiOrange
        ),
        ToolkitTool(
            "logs_ble", R.string.tool_logs_ble_name, R.string.tool_logs_ble_desc,
            Icons.Default.Bluetooth, Screen.BleLogs.route, ToolCategory.DATA, BluetoothBlue
        ),
        ToolkitTool(
            "logs_web", R.string.tool_logs_web_name, R.string.tool_logs_web_desc,
            Icons.Default.Language, Screen.WebLogs.route, ToolCategory.DATA, WebGold
        )
    )

    /** Everything that can be searched or pinned as a favorite. */
    val searchable: List<ToolkitTool> = tools + logs

    val byCategory: Map<ToolCategory, List<ToolkitTool>> = tools.groupBy { it.category }
}
