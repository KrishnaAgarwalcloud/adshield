package com.Archit.adshield

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import android.util.Log
import androidx.core.app.NotificationCompat
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class AdShieldVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var vpnThread: Thread? = null
    private val executor: ExecutorService = Executors.newFixedThreadPool(8)

    @Volatile
    private var running = false

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Log.d(TAG, "Stop command received")
            shutdown()
            stopSelf()
            return START_NOT_STICKY
        }
        Log.d(TAG, "Service started")
        startForegroundWithNotification()
        startVpn()
        return START_NOT_STICKY
    }

    private fun startVpn() {
        if (vpnInterface != null) return

        val blocklist = try {
            Blocklist.fromAssets(this)
        } catch (e: IOException) {
            Log.e(TAG, "Could not load blocklist.txt: ${e.message}")
            stopSelf()
            return
        }
        Log.d(TAG, "Blocklist loaded: ${blocklist.size} domains")

        val iface = Builder()
            .setSession("AdShield")
            .addAddress(VPN_ADDRESS, 32)
            .addDnsServer(DNS_ADDRESS)
            .addRoute(DNS_ADDRESS, 32)
            .establish()

        if (iface == null) {
            Log.e(TAG, "Could not establish the VPN interface")
            stopSelf()
            return
        }

        vpnInterface = iface
        running = true
        isRunning = true
        blockedTotal.value = 0
        recentBlocked.value = emptyList()
        vpnThread = Thread { runPacketLoop(iface, blocklist) }.also { it.start() }
        Log.d(TAG, "VPN interface established")
    }

    private fun runPacketLoop(iface: ParcelFileDescriptor, blocklist: Blocklist) {
        val fd = iface.fileDescriptor
        val output = FileOutputStream(fd)
        val buffer = ByteArray(32767)
        val pollFd = StructPollfd()
        pollFd.fd = fd
        pollFd.events = OsConstants.POLLIN.toShort()
        try {
            while (running) {
                pollFd.revents = 0
                // Wait up to 1 second for a packet, then re-check "running"
                val ready = Os.poll(arrayOf(pollFd), 1000)
                if (ready > 0) {
                    val length = Os.read(fd, buffer, 0, buffer.size)
                    if (length > 0) {
                        handlePacket(buffer, length, blocklist, output)
                    }
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "Packet loop ended: ${e.message}")
        }
        Log.d(TAG, "Packet loop finished")
    }

    private fun handlePacket(
        buffer: ByteArray, length: Int, blocklist: Blocklist, output: FileOutputStream
    ) {
        val query = DnsPacketParser.parse(buffer, length) ?: return

        if (blocklist.isBlocked(query.domain)) {
            blockedTotal.update { it + 1 }
            recentBlocked.update { old ->
                (listOf(query.domain) + old.filter { it != query.domain }).take(30)
            }
            Log.d(TAG, "BLOCKED: ${query.domain}")
            val dnsReply = DnsPacketParser.buildBlockedResponse(query)
            writePacket(output, DnsPacketParser.wrapInIpUdp(query, dnsReply))
        } else {
            Log.v(TAG, "ALLOWED: ${query.domain}")
            executor.execute { forwardQuery(query, output) }
        }
    }

    // Runs on a worker thread: ask the real DNS server and hand its answer back to the app
    private fun forwardQuery(query: DnsQuery, output: FileOutputStream) {
        try {
            DatagramSocket().use { socket ->
                protect(socket) // keep our own traffic out of the VPN
                socket.soTimeout = 5000
                val upstream = InetAddress.getByName(UPSTREAM_DNS)
                socket.send(
                    DatagramPacket(query.dnsPayload, query.dnsPayload.size, upstream, 53)
                )
                val replyBuffer = ByteArray(4096)
                val reply = DatagramPacket(replyBuffer, replyBuffer.size)
                socket.receive(reply)
                val dnsReply = replyBuffer.copyOf(reply.length)
                writePacket(output, DnsPacketParser.wrapInIpUdp(query, dnsReply))
            }
        } catch (e: Exception) {
            Log.d(TAG, "Forward failed for ${query.domain}: ${e.message}")
        }
    }

    // Several threads write to the interface, so only one may write at a time
    private fun writePacket(output: FileOutputStream, packet: ByteArray) {
        synchronized(output) {
            try {
                output.write(packet)
            } catch (e: IOException) {
                Log.d(TAG, "Write failed: ${e.message}")
            }
        }
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID, "AdShield status", NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)

        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AdShield is active")
            .setContentText("Tap to open the app")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        Log.d(TAG, "Service destroyed")
        shutdown()
        super.onDestroy()
    }

    // Called when the user disconnects the VPN from Android's own settings
    override fun onRevoke() {
        Log.d(TAG, "VPN revoked by the system")
        shutdown()
        stopSelf()
        super.onRevoke()
    }

    private fun shutdown() {
        running = false
        vpnThread?.join(3000)        // wait for the packet loop to finish
        vpnThread = null
        executor.shutdownNow()       // stop any lookups still in flight
        vpnInterface?.close()        // closing the interface turns the VPN off
        vpnInterface = null
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        Log.d(TAG, "VPN shut down")
    }

    companion object {
        private const val TAG = "AdShieldVpn"
        private const val CHANNEL_ID = "adshield_status"
        private const val NOTIFICATION_ID = 1
        private const val VPN_ADDRESS = "10.0.0.2"
        private const val DNS_ADDRESS = "10.0.0.1"
        private const val UPSTREAM_DNS = "1.1.1.1"
        const val ACTION_STOP = "com.Archit.adshield.STOP"

        val runningState = MutableStateFlow(false)
        val blockedTotal = MutableStateFlow(0)
        val recentBlocked = MutableStateFlow<List<String>>(emptyList())

        var isRunning: Boolean
            get() = runningState.value
            set(value) {
                runningState.value = value
            }
    }
}