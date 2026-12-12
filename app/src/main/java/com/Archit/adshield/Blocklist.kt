package com.Archit.adshield

import android.content.Context
import java.io.IOException

class Blocklist(private val domains: Set<String>) {

    val size: Int get() = domains.size

    // "ads.tracker.example.com" is blocked if it, or any parent domain, is on the list
    fun isBlocked(domain: String): Boolean {
        var current = domain
        while (true) {
            if (current in domains) return true
            val dot = current.indexOf('.')
            if (dot < 0) return false
            current = current.substring(dot + 1)
        }
    }

    companion object {
        private val IGNORED = setOf(
            "localhost", "localhost.localdomain", "local", "broadcasthost",
            "ip6-localhost", "ip6-loopback", "ip6-localnet",
            "ip6-mcastprefix", "ip6-allnodes", "ip6-allrouters", "ip6-allhosts"
        )

        // Loads every list that exists in the assets folder and merges them into one set
        fun fromAssets(
            context: Context,
            fileNames: List<String> = listOf("blocklist.txt", "blocklist_pro.txt", "blocklist_custom.txt")
        ): Blocklist {
            val set = HashSet<String>()
            for (fileName in fileNames) {
                try {
                    context.assets.open(fileName).bufferedReader().useLines { lines ->
                        for (raw in lines) {
                            val domain = parseLine(raw)
                            if (domain != null) set.add(domain)
                        }
                    }
                } catch (e: IOException) {
                    // a missing list is skipped; we only fail if no list loads at all
                }
            }
            if (set.isEmpty()) throw IOException("No blocklist could be loaded")
            return Blocklist(set)
        }

        // Understands: "domain", "0.0.0.0 domain", "local=/domain/", "||domain^", "*.domain"
        internal fun parseLine(raw: String): String? {
            var line = raw.trim().lowercase()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("!")) return null
            line = line.substringBefore('#').trim()

            line = when {
                line.startsWith("local=/") -> line.removePrefix("local=/").removeSuffix("/")
                line.startsWith("||") -> line.removePrefix("||").substringBefore('^')
                else -> {
                    val parts = line.split(' ', '\t').filter { it.isNotEmpty() }
                    if (parts.isEmpty()) return null
                    if (parts.size >= 2) parts[1] else parts[0]
                }
            }
            line = line.removePrefix("*.")

            if (line in IGNORED) return null
            if (!line.contains('.')) return null
            if (line.none { it.isLetter() }) return null // skips IP-only entries
            return line
        }
    }
}