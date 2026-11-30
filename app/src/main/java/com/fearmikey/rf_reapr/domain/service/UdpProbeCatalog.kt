package com.fearmikey.rf_reapr.domain.service

import com.fearmikey.rf_reapr.domain.model.RiskLevel

/**
 * A UDP service that answered its probe. UDP has no handshake, so only services that reply
 * to a well-formed request can be reported: a silent port may be closed, filtered, or
 * simply running something these probes don't speak.
 */
data class UdpService(
    val port: Int,
    val service: String,
    /** What the reply revealed (version, banner, names), when it could be read. */
    val detail: String? = null,
    /** Null = informational only (no finding is recorded). */
    val risk: RiskLevel? = null,
    val exposureNote: String? = null,
    val remediation: String? = null
)

/** One protocol-correct, read-only request and how to recognise its reply. */
class UdpProbe(
    val port: Int,
    val service: String,
    val payload: ByteArray,
    val risk: RiskLevel?,
    val exposureNote: String?,
    val remediation: String?,
    /** Returns null when the datagram is not a reply of this protocol; otherwise the detail text (may be empty). */
    private val recognise: (ByteArray) -> String?
) {
    fun interpret(response: ByteArray): UdpService? {
        val detail = recognise(response) ?: return null
        return UdpService(port, service, detail.ifBlank { null }, risk, exposureNote, remediation)
    }
}

/**
 * The fixed set of UDP probes used by the Port Scanner. Every request is an ordinary
 * client query of its protocol (nothing is written, authenticated or exploited), and each
 * reply is validated structurally so stray datagrams aren't reported as services.
 * Pure Kotlin: the socket I/O lives in PortScannerRepositoryImpl.
 */
object UdpProbeCatalog {

    /** Marker used as the transaction id in probes that carry one ("RF"). */
    private const val ID_HI = 0x52
    private const val ID_LO = 0x46

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }
    private fun ByteArray.u(index: Int) = this[index].toInt() and 0xFF
    private fun printable(data: ByteArray, from: Int, length: Int): String =
        String(data, from, length.coerceAtMost(data.size - from).coerceAtLeast(0), Charsets.ISO_8859_1)
            .filter { it.code in 32..126 }.trim()

    private fun dnsName(name: String): ByteArray =
        name.split('.').filter { it.isNotEmpty() }.fold(ByteArray(0)) { acc, label ->
            acc + byteArrayOf(label.length.toByte()) + label.toByteArray(Charsets.US_ASCII)
        } + byteArrayOf(0)

    // ---- DNS (53): NS query for the root ------------------------------------------------

    private val dns = UdpProbe(
        port = 53, service = "DNS",
        payload = bytes(ID_HI, ID_LO, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0) + bytes(0x00, 0x00, 0x02, 0x00, 0x01),
        risk = null, exposureNote = null, remediation = null
    ) { r ->
        if (r.size < 12 || r.u(0) != ID_HI || r.u(1) != ID_LO || r.u(2) and 0x80 == 0) return@UdpProbe null
        val rcode = when (r.u(3) and 0x0F) { 0 -> "NOERROR"; 2 -> "SERVFAIL"; 3 -> "NXDOMAIN"; 5 -> "REFUSED"; else -> "rcode ${r.u(3) and 0x0F}" }
        "$rcode, recursion " + if (r.u(3) and 0x80 != 0) "available" else "not offered"
    }

    // ---- TFTP (69): read request for a file that can't exist -----------------------------

    private val tftp = UdpProbe(
        port = 69, service = "TFTP",
        payload = bytes(0, 1) + "rf-reapr-probe.none".toByteArray(Charsets.US_ASCII) + bytes(0) +
            "octet".toByteArray(Charsets.US_ASCII) + bytes(0),
        risk = RiskLevel.MEDIUM,
        exposureNote = "TFTP has no authentication or encryption: anyone who can reach it can read (and often write) " +
            "files such as device configurations and firmware.",
        remediation = "Disable TFTP, or restrict it to the provisioning VLAN and make the served directory read-only."
    ) { r ->
        if (r.size < 4 || r.u(0) != 0) return@UdpProbe null
        when (r.u(1)) {
            3 -> "Server returned data for an arbitrary file name"
            5 -> "Error ${r.u(3)}" + printable(r, 4, r.size - 4).takeIf { it.isNotEmpty() }?.let { ": $it" }.orEmpty()
            else -> null
        }
    }

    // ---- NTP (123): client request -------------------------------------------------------

    private val ntp = UdpProbe(
        port = 123, service = "NTP",
        payload = ByteArray(48).also { it[0] = 0x23 }, // LI 0, version 4, mode 3 (client)
        risk = null, exposureNote = null, remediation = null
    ) { r ->
        if (r.size < 48) return@UdpProbe null
        val mode = r.u(0) and 0x07
        if (mode != 4 && mode != 5) return@UdpProbe null
        "Version ${(r.u(0) shr 3) and 0x07}, stratum ${r.u(1)}"
    }

    // ---- NetBIOS name service (137): node status query -----------------------------------

    private val netbios = UdpProbe(
        port = 137, service = "NetBIOS-NS",
        payload = bytes(ID_HI, ID_LO, 0x00, 0x00, 0, 1, 0, 0, 0, 0, 0, 0, 0x20) +
            // "*" followed by 15 NULs, first-level encoded (each nibble + 'A').
            ("CK" + "AA".repeat(15)).toByteArray(Charsets.US_ASCII) + bytes(0x00, 0x00, 0x21, 0x00, 0x01),
        risk = RiskLevel.LOW,
        exposureNote = "The NetBIOS name service discloses host, domain and logged-in user names to anyone on the " +
            "network and enables name-spoofing (NBT-NS poisoning) attacks.",
        remediation = "Disable NetBIOS over TCP/IP where it isn't needed and block UDP 137 at network boundaries."
    ) { r ->
        if (r.size < 57 || r.u(0) != ID_HI || r.u(1) != ID_LO || r.u(2) and 0x80 == 0) return@UdpProbe null
        val count = r.u(56)
        val names = (0 until count).mapNotNull { i ->
            val offset = 57 + i * 18
            if (offset + 15 > r.size) null else printable(r, offset, 15).takeIf { it.isNotEmpty() }
        }.distinct()
        if (names.isEmpty()) "Node status reply" else "Names: ${names.take(6).joinToString()}"
    }

    // ---- SNMP (161): v1 GET sysDescr.0 with community "public" ---------------------------

    private val sysDescrOid = bytes(0x06, 0x08, 0x2B, 0x06, 0x01, 0x02, 0x01, 0x01, 0x01, 0x00)

    private val snmp = UdpProbe(
        port = 161, service = "SNMP",
        payload = bytes(0x30, 0x29, 0x02, 0x01, 0x00, 0x04, 0x06) + "public".toByteArray(Charsets.US_ASCII) +
            bytes(0xA0, 0x1C, 0x02, 0x04, ID_HI, ID_LO, ID_HI, ID_LO, 0x02, 0x01, 0x00, 0x02, 0x01, 0x00, 0x30, 0x0E, 0x30, 0x0C) +
            sysDescrOid + bytes(0x05, 0x00),
        risk = RiskLevel.HIGH,
        exposureNote = "The device answers SNMP with the default community \"public\", exposing its configuration, " +
            "interfaces and neighbours to anyone on the network.",
        remediation = "Change the community string, restrict SNMP to the management network, or move to SNMPv3 with authentication."
    ) { r ->
        // A GetResponse (0xA2) inside a SEQUENCE; anything else isn't an SNMP answer to us.
        if (r.size < 20 || r.u(0) != 0x30 || r.none { (it.toInt() and 0xFF) == 0xA2 }) return@UdpProbe null
        val at = indexOf(r, sysDescrOid)
        val value = if (at >= 0) at + sysDescrOid.size else -1
        if (value in 0 until r.size - 2 && r.u(value) == 0x04) {
            // BER length: short form, or 0x81 / 0x82 followed by the length bytes.
            val first = r.u(value + 1)
            val (length, start) = when {
                first < 0x80 -> first to value + 2
                first == 0x81 && value + 2 < r.size -> r.u(value + 2) to value + 3
                first == 0x82 && value + 3 < r.size -> ((r.u(value + 2) shl 8) or r.u(value + 3)) to value + 4
                else -> 0 to r.size
            }
            printable(r, start, length).take(160)
        } else {
            ""
        }
    }

    // ---- IPMI / RMCP (623): ASF presence ping --------------------------------------------

    private val ipmi = UdpProbe(
        port = 623, service = "IPMI (RMCP)",
        payload = bytes(0x06, 0x00, 0xFF, 0x06, 0x00, 0x00, 0x11, 0xBE, 0x80, 0x00, 0x00, 0x00),
        risk = RiskLevel.HIGH,
        exposureNote = "A baseboard management controller (BMC) is reachable. IPMI 2.0 leaks password hashes to " +
            "unauthenticated clients by design, and BMCs give full out-of-band control of the server.",
        remediation = "Put BMC interfaces on an isolated management network, set strong unique passwords and disable IPMI-over-LAN where unused."
    ) { r ->
        if (r.size < 12 || r.u(0) != 0x06 || r.u(3) != 0x06 || r.u(8) != 0x40) return@UdpProbe null
        "ASF presence pong" + if (r.size > 20 && r.u(20) and 0x80 != 0) ", IPMI supported" else ""
    }

    // ---- SSDP / UPnP (1900): unicast M-SEARCH --------------------------------------------

    private val ssdp = UdpProbe(
        port = 1900, service = "SSDP (UPnP)",
        payload = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 1\r\nST: ssdp:all\r\n\r\n")
            .toByteArray(Charsets.US_ASCII),
        risk = RiskLevel.LOW,
        exposureNote = "The device advertises UPnP services. On a gateway this can let any LAN host open ports to the " +
            "internet; elsewhere it discloses device model and firmware.",
        remediation = "Disable UPnP where it isn't needed; audit the gateway with the UPnP/NAT-PMP Auditor."
    ) { r ->
        val text = String(r, Charsets.ISO_8859_1)
        if (!text.startsWith("HTTP/1.1 200") && !text.startsWith("HTTP/1.0 200")) return@UdpProbe null
        text.lineSequence().firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
            ?.substringAfter(':')?.filter { it.code in 32..126 }?.trim()?.take(160).orEmpty()
    }

    // ---- mDNS (5353): unicast-response service enumeration -------------------------------

    private val mdns = UdpProbe(
        port = 5353, service = "mDNS",
        payload = bytes(0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0) + dnsName("_services._dns-sd._udp.local") +
            bytes(0x00, 0x0C, 0x80, 0x01), // PTR, class IN with the unicast-response bit
        risk = null, exposureNote = null, remediation = null
    ) { r ->
        if (r.size < 12 || r.u(2) and 0x80 == 0) return@UdpProbe null
        val answers = (r.u(6) shl 8) or r.u(7)
        "$answers service type${if (answers == 1) "" else "s"} advertised"
    }

    // ---- CoAP (5683): GET /.well-known/core ----------------------------------------------

    private val coap = UdpProbe(
        port = 5683, service = "CoAP",
        payload = bytes(0x40, 0x01, ID_HI, ID_LO, 0xBB) + ".well-known".toByteArray(Charsets.US_ASCII) +
            bytes(0x04) + "core".toByteArray(Charsets.US_ASCII),
        risk = RiskLevel.LOW,
        exposureNote = "An IoT device answers unauthenticated CoAP requests and lists its resources.",
        remediation = "Restrict CoAP to the device's controller, or enable DTLS (coaps) if the device supports it."
    ) { r ->
        if (r.size < 4 || (r.u(0) shr 6) != 1 || r.u(2) != ID_HI || r.u(3) != ID_LO) return@UdpProbe null
        val code = r.u(1)
        if (code == 0) return@UdpProbe null
        val marker = r.indexOfFirst { (it.toInt() and 0xFF) == 0xFF }
        val body = if (marker in 4 until r.size - 1) printable(r, marker + 1, r.size - marker - 1).take(120) else ""
        "Response ${code shr 5}.%02d".format(code and 0x1F) + if (body.isNotEmpty()) ": $body" else ""
    }

    val probes: List<UdpProbe> = listOf(dns, tftp, ntp, netbios, snmp, ipmi, ssdp, mdns, coap)

    val ports: List<Int> get() = probes.map { it.port }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }
}
