package com.fearmikey.rf_reapr.data.local

/**
 * Main-menu favorites were stored by the tool's English display name up to 1.6.2, which
 * broke whenever a tool was renamed and cannot work once names are translated. They are
 * stored by ToolkitTool.id now; this maps the old names (as shipped in 1.6.0-1.6.2) once.
 */
object FavoriteToolsMigration {
    /** Stored under "favorite_tools_version"; 1 = names, 2 = ids. */
    const val VERSION = 2

    private val nameToId = mapOf(
        "Network Discovery" to "network_discovery",
        "Service Discovery" to "service_discovery",
        "DHCP Monitor" to "network_monitor",
        "ARP Spoofing Detector" to "arp_detector",
        "Known Devices" to "known_devices",
        "Port Scanner" to "port_scanner",
        "UPnP/NAT-PMP Auditor" to "upnp_auditor",
        "DNS Security Auditor" to "dns_auditor",
        "Captive Portal Detector" to "captive_portal",
        "SNMP Browser" to "snmp_browser",
        "Ping Tool" to "ping",
        "Visual Traceroute" to "traceroute",
        "iPerf Tester" to "iperf",
        "Packet Capture" to "packet_capture",
        "DNS Query Tool" to "dns_query",
        "Wake-on-LAN Injector" to "wake_on_lan",
        "WiFi Spectrum Analyzer" to "wifi_analyzer",
        "Wi-Fi Site Survey" to "site_survey",
        "Geotagged Survey" to "geo_survey",
        "WPS PIN Calculator" to "wps_pin",
        "Bluetooth Proximity Finder" to "bluetooth_finder",
        "Cellular Tower Recon" to "cellular_recon",
        "SDR Controller" to "sdr",
        "NFC Scanner" to "nfc_scanner",
        "HID Injector" to "hid_injector",
        "USB OTG Auditor" to "usb_otg",
        "Magnetometer" to "magnetometer",
        "Evidence Capture" to "evidence_capture",
        "Website Inspector" to "website_inspector",
        "Subdomain Enumerator" to "subdomain_finder",
        "TLS Cipher Scanner" to "tls_scanner",
        "Cloud Asset Discovery" to "cloud_assets",
        "Certificate Decoder" to "cert_decoder",
        "Cloud Recon (Shodan)" to "shodan",
        "Threat Intel (AbuseIPDB)" to "threat_intel",
        "HaveIBeenPwned Checker" to "hibp",
        "Google Dorks Recon" to "google_dorks",
        "Username OSINT" to "username_osint",
        "Phone Number OSINT" to "phone_osint",
        "EXIF Metadata Inspector" to "exif_inspector",
        "Subnet Calculator" to "subnet_calculator",
        "MAC OUI Lookup" to "mac_lookup",
        "Hash Calculator" to "hash_calculator",
        "Payload Encoder / JWT" to "payload_encoder",
        "Reverse Shell Cheatsheet" to "reverse_shells",
        "Engagement & Scope" to "engagement",
        "Findings" to "findings",
        "Audit Checklists" to "checklists",
        "Report Generator" to "report_builder",
        "Audit History" to "audit_history",
        "Scan Logs" to "scan_logs",
        "Activity Timeline" to "timeline",
        "Encrypted Backup" to "backup",
        "Recycle Bin" to "recycle_bin",
        "Audit Mode Logs" to "logs_audit",
        "Network Discovery Logs" to "logs_topology",
        "Port Scanning Logs" to "logs_port",
        "SNMP Browser Logs" to "logs_snmp",
        "Ping Report Logs" to "logs_ping",
        "iPerf Tester Logs" to "logs_iperf",
        "Packet Capture Logs" to "logs_pcap",
        "WiFi Spectrum Logs" to "logs_wifi",
        "Bluetooth Scanning Logs" to "logs_ble",
        "Website Inspector Logs" to "logs_web",
    )

    /** Ids every old name maps to (ToolCatalogTest checks they all still exist). */
    val targetIds: Collection<String> get() = nameToId.values

    /** Unknown names (tools removed since) are dropped; values that already are ids are kept. */
    fun namesToIds(stored: Set<String>): Set<String> {
        val ids = nameToId.values.toSet()
        return stored.mapNotNull { entry -> nameToId[entry] ?: entry.takeIf { it in ids } }.toSet()
    }
}
