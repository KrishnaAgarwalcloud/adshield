package com.Archit.adshield

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocklistTest {

    private val list = Blocklist(setOf("doubleclick.net", "ads.example.com"))

    @Test
    fun blocksListedDomain() {
        assertTrue(list.isBlocked("doubleclick.net"))
    }

    @Test
    fun blocksSubdomainOfListedDomain() {
        assertTrue(list.isBlocked("stats.g.doubleclick.net"))
    }

    @Test
    fun doesNotBlockUnrelatedDomain() {
        assertFalse(list.isBlocked("wikipedia.org"))
    }

    @Test
    fun doesNotBlockParentOfListedSubdomain() {
        // only ads.example.com is listed, so example.com itself must stay reachable
        assertFalse(list.isBlocked("example.com"))
    }

    @Test
    fun parsesPlainDomain() {
        assertEquals("ads.example.com", Blocklist.parseLine("ads.example.com"))
    }

    @Test
    fun parsesHostsLine() {
        assertEquals("ads.example.com", Blocklist.parseLine("0.0.0.0 ads.example.com"))
    }

    @Test
    fun parsesDnsmasqLine() {
        assertEquals("ads.example.com", Blocklist.parseLine("local=/ads.example.com/"))
    }

    @Test
    fun parsesAdblockLine() {
        assertEquals("ads.example.com", Blocklist.parseLine("||ads.example.com^"))
    }

    @Test
    fun removesWildcardPrefix() {
        assertEquals("example.com", Blocklist.parseLine("*.example.com"))
    }

    @Test
    fun lowercasesDomains() {
        assertEquals("ads.example.com", Blocklist.parseLine("ADS.Example.COM"))
    }

    @Test
    fun ignoresCommentsAndJunkLines() {
        assertNull(Blocklist.parseLine("# a comment"))
        assertNull(Blocklist.parseLine("! another comment"))
        assertNull(Blocklist.parseLine(""))
        assertNull(Blocklist.parseLine("localhost"))
        assertNull(Blocklist.parseLine("127.0.0.1 localhost"))
        assertNull(Blocklist.parseLine("0.0.0.0 0.0.0.0"))
    }
}