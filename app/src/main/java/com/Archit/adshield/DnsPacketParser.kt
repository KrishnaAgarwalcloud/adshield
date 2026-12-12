package com.Archit.adshield

object DnsPacketParser {

    // Returns the domain asked for in an IPv4 UDP DNS query, or null if the packet isn't one.
    fun extractDomain(packet: ByteArray, length: Int): String? {
        if (length < 20) return null

        val version = (packet[0].toInt() shr 4) and 0x0F
        if (version != 4) return null

        val ipHeaderLength = (packet[0].toInt() and 0x0F) * 4
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // 17 = UDP

        val udpStart = ipHeaderLength
        val dnsStart = udpStart + 8
        if (length < dnsStart + 12) return null

        val destPort = ((packet[udpStart + 2].toInt() and 0xFF) shl 8) or
                (packet[udpStart + 3].toInt() and 0xFF)
        if (destPort != 53) return null

        return readName(packet, dnsStart + 12, length)
    }

    private fun readName(packet: ByteArray, start: Int, length: Int): String? {
        val labels = mutableListOf<String>()
        var pos = start
        while (pos < length) {
            val labelLength = packet[pos].toInt() and 0xFF
            if (labelLength == 0) break
            if (labelLength > 63) return null
            pos++
            if (pos + labelLength > length) return null
            labels.add(String(packet, pos, labelLength, Charsets.US_ASCII))
            pos += labelLength
        }
        return if (labels.isEmpty()) null else labels.joinToString(".").lowercase()
    }
}