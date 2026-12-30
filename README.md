<h1 align="center"><img src="docs/readme/header.svg" width="100%" alt="RF-REAPR: Reconnaissance, Evaluation, Analysis, and Penetration Reporting"></h1>

<p align="center">
  <a href="https://github.com/fearmikey/RF_REAPR/releases"><img src="https://img.shields.io/badge/version-1.7.2-00B0FF.svg?style=for-the-badge&labelColor=0A1929" alt="Version 1.7.1"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-00C853?style=for-the-badge&labelColor=0A1929" alt="license MIT"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-00C853?style=for-the-badge&labelColor=0A1929" alt="Android 8.0+">
</p>

<p align="center">
  <a href="#toolkit">Toolkit</a> ·
  <a href="#features">Features</a> ·
  <a href="#tech-stack">Tech stack</a> ·
  <a href="#getting-started">Getting started</a> ·
  <a href="#disclaimer">Disclaimer</a>
</p>

RF-REAPR is a comprehensive Android-based security auditing and network reconnaissance tool. Designed for security professionals and enthusiasts, it provides a suite of tools to analyze, map, and evaluate the security posture of various network and radio frequency environments.

<table align="center">
  <tr>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="160" alt="Toolkit"><br><sub>Toolkit</sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="160" alt="Audit mode"><br><sub>Audit mode</sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="160" alt="Port scanner"><br><sub>Port scanner</sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="160" alt="Wi-Fi spectrum"><br><sub>Wi-Fi spectrum</sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/9.png" width="160" alt="Network map"><br><sub>Network map</sub></td>
  </tr>
</table>

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Toolkit

```text
rf-reapr/
├── engagements/   scope, shared findings, audit mode, timeline, known devices
├── compliance/    checklists, evidence capture, report builder
├── network/       topology map, port scanner, pcap, iperf3, snmp, dns, rdap
├── wireless/      wi-fi, bluetooth, cellular, nfc, sdr, site survey
├── web+osint/     header grading, dorks, breach check, certs, exif, hashes
├── physical/      magnetometer, usb otg, hid
└── data/          local only, encrypted keys, optional app lock + SQLCipher
```

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Features

RF-REAPR integrates a wide range of security modules:

### Toolkit Dashboard & Operation Modes
*   **Centralized Dashboard**: Categorized security audit toolkit with instant access to network, wireless, web, physical, and compliance modules.
*   **Passive vs. Active Modes**: Global stealth mode toggle to inhibit active network transmissions when operating in sensitive environments.
*   **Background Scanning Service**: Persistent foreground service with real-time progress notifications and accurate scan time estimation (ETA).
*   **Favorites & Search**: Pin frequently used tools and search the toolkit by name or keyword.

### Engagements, Findings & Audit Mode
*   **Engagements & Scope**: Active project with an authorized scope; out-of-scope targets are flagged before scanning, or refused outright with the optional **Strict scope** setting.
*   **Shared Findings**: De-duplicated findings from every tool with triage status, notes, regression detection, compliance control suggestions and optional CVSS 3.1 / CWE classification. Export as CSV, JSON, Markdown, HTML or DefectDojo JSON.
*   **Audit Mode**: Guided multi-check audit (network, gateway integrity, Bluetooth trackers, cellular) with A-F grading, Markdown/HTML reports and run-to-run history comparison.
*   **Engagement Timeline**: Chronological view of logs, findings, evidence, scans and audit runs.
*   **Nmap Import**: Bring Nmap XML results into the network history and findings.
*   **Known Devices**: Per-project MAC allowlist; unknown devices on the network are flagged.
*   **Encrypted Backup**: Password-protected backup and restore of all local data.

### Compliance & Auditing
*   **Audit Checklists**: Built-in checklists for various security frameworks (ISO 27001, SOC2, etc.).
*   **Evidence Capture**: Integrated camera system to capture and tag physical security evidence with FOSS location tagging.
*   **Evidence Gallery**: Organize and review collected evidence by project and folder, with SHA-256 integrity verification and links to findings.
*   **Report Builder**: PDF/DOCX reports with findings, related controls and hashed evidence.
*   **Recycle Bin**: Secure deletion with an automated 30-day retention and cleanup worker.

### Network Discovery & Analysis
*   **Network Topology Map**: Interactive visualization of network structure and connected devices with persistent state.
*   **Port Scanner**: Identify open TCP ports and potential vulnerabilities on network devices, plus read-only probes for common UDP services (DNS, TFTP, NTP, NetBIOS, SNMP, IPMI, SSDP, mDNS, CoAP).
*   **Packet Capture (PCAP)**: Integrated traffic capture (VPN or Root) for deep packet analysis.
*   **Website Inspector**: A-F security header grading with cookie and CORS checks.
*   **Ping Tool**: Network latency and connectivity testing.
*   **Network Throughput (iPerf)**: High-performance bandwidth testing via integrated native iperf3.
*   **SNMP Browser**: Query and analyze network devices using the SNMP protocol.
*   **Shodan Intelligence**: Search for host details and vulnerabilities using the Shodan API, with InternetDB fallback for quick, no-key IP recon.
*   **DNS Enumerator & Query**: Subdomain discovery and custom DNS record querying (A, AAAA, MX, TXT, NS).
*   **Captive Portal Detector**: Test network connectivity and detect captive portal redirects.
*   **MAC Vendor Lookup & Subnet Calculator**: Identify hardware vendors from OUI MACs and calculate CIDR ranges.
*   **Wake-on-LAN (WoL) Injector**: Wake remote hosts via WoL magic packets.
*   **Network Monitor**: Watch the network for new, unknown and departed devices.
*   **RDAP Auditor**: Query registration data for domains and IP ranges.

### Wireless Auditing
*   **Bluetooth Proximity Finder**: Locate and track BLE devices based on signal strength (RSSI).
*   **Wi-Fi Fingerprinting**: Analyze Wi-Fi environments, channel distribution, and signal quality.
*   **Cellular Tower Recon**: Analyze cellular network towers, signal metrics, and operator information.
*   **WPS PIN Calculator**: Audit router WPS PIN algorithms and security status.
*   **SDR Controller**: Real-time spectrum analysis and waterfall display via RTL-SDR (rtl_tcp).
*   **NFC Scanner**: Read and analyze NFC tag data and technology types.
*   **BLE GATT Inspector**: Read-only enumeration of a BLE device's services and characteristics.
*   **Geotagged Survey**: Passive Wi-Fi/BLE/cell logging with GPS, exported to WiGLE CSV, KML or GPX (never uploaded).
*   **Wi-Fi Site Survey**: Measure signal on a floor plan and view an interpolated heatmap.

### Web, OSINT & Infrastructure Security
*   **Username OSINT Recon**: Search for accounts and digital footprints across 30+ platforms.
*   **Phone Number OSINT**: E.164 phone number analysis, carrier validation, and country formatting.
*   **Google Dorks Generator**: Generate targeted search dorks for exposed files, admin portals, and open directories.
*   **Threat Intelligence Aggregator**: AbuseIPDB IP reputation lookups with clear verdicts and abuse categories.
*   **Breach Check (HIBP)**: Account breach lookups plus a key-free Pwned Passwords check (k-anonymity; only a 5-character hash prefix is sent).
*   **Cloud Asset Scanner**: Find anonymously listable cloud storage buckets for a target name.
*   **EXIF Metadata Inspector**: Analyze image EXIF tags, GPS coordinates, and generate scrubbed images.
*   **Payload Encoder / Decoder**: Convert payloads between 11 formats (URL, Base64, Hex, HTML entities, and more) and analyze JWTs.
*   **Cert Decoder**: Decode and inspect SSL/TLS X.509 certificate chains.
*   **Hash Calculator**: Compute MD5, SHA-1, SHA-256, and SHA-512 cryptographic hashes.
*   **Reverse Shell Cheatsheet**: Reference payload generator for authorized penetration testing.

### Physical & Hardware Tools
*   **Magnetometer**: Detect magnetic fields and hidden electronic devices.
*   **USB OTG Auditor**: Inspect connected USB hardware and OTG storage devices.
*   **HID Injector**: Payload planner and interactive Ducky Script Builder with Storage Access Framework (SAF) USB drive support.

### Logging, Privacy & FOSS Compliance
*   **100% FOSS & Offline-First**: Zero proprietary SDKs or tracking frameworks (F-Droid reproducible build compliant).
*   **Centralized Logging**: Specialized log views for Wi-Fi, BLE, Port Scanning, Web, and Ping modules.
*   **Local Storage**: Robust data persistence using Room database for sessions, nodes, and evidence.
*   **Data Protection**: Android cloud backup and device transfer are disabled, API keys are encrypted with the device keystore, and optional settings add an app lock (biometrics or screen lock), screenshot blocking and SQLCipher database encryption.

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Tech Stack

*   **Language**: [Kotlin](https://kotlinlang.org/)
*   **UI Framework**: [Jetpack Compose](https://developer.android.com/jetpack/compose) (Material 3)
*   **Database**: [Room](https://developer.android.com/training/data-storage/room)
*   **Networking**: [Retrofit](https://square.github.io/retrofit/) & [OkHttp](https://square.github.io/okhttp/)
*   **Architecture**: MVVM (Model-View-ViewModel) with Repository Pattern
*   **Concurrency**: [Kotlin Coroutines](https://kotlinlang.org/docs/coroutines-overview.html) & Flow

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Getting Started

### Prerequisites

*   Android 8.0 (API level 26) or higher.
*   Android Studio Ladybug or newer.

### Installation

#### Option 1: Download APK (Recommended for users)
1.  Download the latest `RF_REAPR-<version>.apk` from the [Releases](https://github.com/fearmikey/RF_REAPR/releases) page of this repository (releases up to 1.6.0 used `app-release.apk`). Release APKs are built reproducibly from the tagged commit, and F-Droid will ship the same signed APK once the app is listed there ([in review](https://gitlab.com/fdroid/fdroiddata/-/merge_requests/59100)).
2.  Transfer the APK to your Android device and install it (you may need to "Allow installation from unknown sources").

#### Option 2: Build from Source (Recommended for developers)
1.  Clone the repository:
    ```bash
    git clone --recurse-submodules https://github.com/fearmikey/RF_REAPR.git
    ```
    (If you already cloned without submodules, run `git submodule update --init --recursive`; the native iperf3 library is built from the `app/src/main/cpp/iperf3` submodule.)
2.  Open the project in **Android Studio**.
3.  Build and run the app on your physical device.

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## Disclaimer

RF-REAPR is intended for **educational and authorized security auditing purposes only**. Unauthorized access to networks or devices is illegal. The developers assume no liability for misuse of this tool.

<p align="center"><img src="docs/readme/divider.svg" width="100%" alt=""></p>

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
