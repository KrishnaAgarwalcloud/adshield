package com.Archit.adshield

// Everything we need to know about one DNS question that arrived on the VPN interface
class DnsQuery(
    val sourceAddress: ByteArray,
    val destAddress: ByteArray,
    val sourcePort: Int,
    val destPort: Int,
    val dnsPayload: ByteArray,
    val domain: String,
    val questionEnd: Int
)

object DnsPacketParser {

    // Returns a DnsQuery if the packet is an IPv4 UDP DNS question, otherwise null.
    fun parse(packet: ByteArray, length: Int): DnsQuery? {
        if (length < 20) return null

        val version = (packet[0].toInt() shr 4) and 0x0F
        if (version != 4) return null

        val ipHeaderLength = (packet[0].toInt() and 0x0F) * 4
        val totalLength = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // 17 = UDP

        val udpStart = ipHeaderLength
        val dnsStart = udpStart + 8
        val end = minOf(length, totalLength)
        if (end < dnsStart + 12) return null

        val sourcePort = ((packet[udpStart].toInt() and 0xFF) shl 8) or
                (packet[udpStart + 1].toInt() and 0xFF)
        val destPort = ((packet[udpStart + 2].toInt() and 0xFF) shl 8) or
                (packet[udpStart + 3].toInt() and 0xFF)
        if (destPort != 53) return null

        val dns = packet.copyOfRange(dnsStart, end)

        val isResponse = (dns[2].toInt() and 0x80) != 0
        if (isResponse) return null
        val questionCount = ((dns[4].toInt() and 0xFF) shl 8) or (dns[5].toInt() and 0xFF)
        if (questionCount < 1) return null

        val (domain, questionEnd) = readQuestion(dns) ?: return null

        return DnsQuery(
            sourceAddress = packet.copyOfRange(12, 16),
            destAddress = packet.copyOfRange(16, 20),
            sourcePort = sourcePort,
            destPort = destPort,
            dnsPayload = dns,
            domain = domain,
            questionEnd = questionEnd
        )
    }

    // Reads the first question: returns the domain name and where the question section ends
    private fun readQuestion(dns: ByteArray): Pair<String, Int>? {
        val labels = mutableListOf<String>()
        var pos = 12
        while (true) {
            if (pos >= dns.size) return null
            val labelLength = dns[pos].toInt() and 0xFF
            if (labelLength == 0) {
                pos++
                break
            }
            if (labelLength > 63) return null
            pos++
            if (pos + labelLength > dns.size) return null
            labels.add(String(dns, pos, labelLength, Charsets.US_ASCII))
            pos += labelLength
        }
        if (pos + 4 > dns.size) return null
        pos += 4 // skip QTYPE and QCLASS
        if (labels.isEmpty()) return null
        return Pair(labels.joinToString(".").lowercase(), pos)
    }

    // A DNS reply that says "this domain does not exist" (NXDOMAIN)
    fun buildBlockedResponse(query: DnsQuery): ByteArray {
        val response = query.dnsPayload.copyOfRange(0, query.questionEnd)
        response[2] = (response[2].toInt() or 0x80).toByte()                       // QR = 1: this is a response
        response[3] = ((response[3].toInt() and 0x70) or 0x80 or 0x03).toByte()   // RA = 1, RCODE = 3 (NXDOMAIN)
        for (i in 6..11) response[i] = 0                                          // no answer/authority/extra records
        return response
    }

    // Wraps a DNS answer in IPv4 + UDP headers, with source and destination swapped
    fun wrapInIpUdp(query: DnsQuery, dns: ByteArray): ByteArray {
        val udpLength = 8 + dns.size
        val total = 20 + udpLength
        val out = ByteArray(total)

        out[0] = 0x45                                  // IPv4, 20-byte header
        out[2] = (total shr 8).toByte()
        out[3] = total.toByte()
        out[6] = 0x40                                  // "don't fragment"
        out[8] = 64                                    // time to live
        out[9] = 17                                    // UDP
        System.arraycopy(query.destAddress, 0, out, 12, 4)    // reply comes FROM the DNS server address
        System.arraycopy(query.sourceAddress, 0, out, 16, 4)  // and goes TO the app's address
        val ipChecksum = checksum(out, 0, 20)
        out[10] = (ipChecksum shr 8).toByte()
        out[11] = ipChecksum.toByte()

        out[20] = (query.destPort shr 8).toByte()      // from port 53
        out[21] = query.destPort.toByte()
        out[22] = (query.sourcePort shr 8).toByte()    // to the app's port
        out[23] = query.sourcePort.toByte()
        out[24] = (udpLength shr 8).toByte()
        out[25] = udpLength.toByte()
        // UDP checksum stays 0, which is allowed for IPv4

        System.arraycopy(dns, 0, out, 28, dns.size)
        return out
    }

    private fun checksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var i = offset
        while (i < offset + length) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        while ((sum shr 16) != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv() and 0xFFFF
    }
}