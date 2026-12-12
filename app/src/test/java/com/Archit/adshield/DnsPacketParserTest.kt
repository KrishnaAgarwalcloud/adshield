package com.Archit.adshield

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DnsPacketParserTest {

    // Builds a realistic IPv4 + UDP + DNS question packet for the given domain
    private fun buildQueryPacket(domain: String, destPort: Int = 53): ByteArray {
        val dns = ByteArrayOutputStream()
        // id, flags (standard query), 1 question, no other records
        dns.write(byteArrayOf(0x12, 0x34, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0))
        for (label in domain.split('.')) {
            dns.write(label.length)
            dns.write(label.toByteArray(Charsets.US_ASCII))
        }
        dns.write(0)                          // end of the name
        dns.write(byteArrayOf(0, 1, 0, 1))    // type A, class IN
        val dnsBytes = dns.toByteArray()

        val udpLength = 8 + dnsBytes.size
        val total = 20 + udpLength
        val packet = ByteArray(total)
        packet[0] = 0x45                      // IPv4, 20-byte header
        packet[2] = (total shr 8).toByte()
        packet[3] = total.toByte()
        packet[8] = 64                        // time to live
        packet[9] = 17                        // UDP
        packet[12] = 10; packet[13] = 0; packet[14] = 0; packet[15] = 2   // from 10.0.0.2
        packet[16] = 10; packet[17] = 0; packet[18] = 0; packet[19] = 1   // to 10.0.0.1
        packet[20] = 0x30; packet[21] = 0x39  // source port 12345
        packet[22] = (destPort shr 8).toByte()
        packet[23] = destPort.toByte()
        packet[24] = (udpLength shr 8).toByte()
        packet[25] = udpLength.toByte()
        System.arraycopy(dnsBytes, 0, packet, 28, dnsBytes.size)
        return packet
    }

    @Test
    fun parsesDomainFromDnsQuery() {
        val packet = buildQueryPacket("www.Example.com")
        val query = DnsPacketParser.parse(packet, packet.size)
        assertNotNull(query)
        assertEquals("www.example.com", query!!.domain)
        assertEquals(12345, query.sourcePort)
        assertEquals(53, query.destPort)
    }

    @Test
    fun ignoresPacketsNotSentToPort53() {
        val packet = buildQueryPacket("example.com", destPort = 80)
        assertNull(DnsPacketParser.parse(packet, packet.size))
    }

    @Test
    fun ignoresTooShortPackets() {
        assertNull(DnsPacketParser.parse(ByteArray(10), 10))
    }

    @Test
    fun blockedResponseSaysDomainDoesNotExist() {
        val packet = buildQueryPacket("ads.example.com")
        val query = DnsPacketParser.parse(packet, packet.size)!!
        val response = DnsPacketParser.buildBlockedResponse(query)

        assertEquals(0x12.toByte(), response[0])               // same query id as the question
        assertEquals(0x80, response[2].toInt() and 0x80)       // "this is a response" flag is set
        assertEquals(3, response[3].toInt() and 0x0F)          // error code 3 = NXDOMAIN
    }

    @Test
    fun replyPacketSwapsAddressesAndHasValidChecksum() {
        val packet = buildQueryPacket("example.com")
        val query = DnsPacketParser.parse(packet, packet.size)!!
        val reply = DnsPacketParser.wrapInIpUdp(query, byteArrayOf(1, 2, 3))

        assertEquals(1, reply[15].toInt())   // reply comes from 10.0.0.1
        assertEquals(2, reply[19].toInt())   // and goes to 10.0.0.2

        // A correct IPv4 header always sums to 0xFFFF (checksum included)
        var sum = 0
        for (i in 0 until 20 step 2) {
            sum += ((reply[i].toInt() and 0xFF) shl 8) or (reply[i + 1].toInt() and 0xFF)
        }
        while ((sum shr 16) != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        assertEquals(0xFFFF, sum)
    }
}