package com.pingdns.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.VpnService
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Local-only DNS VPN service with:
 * - Virtual DNS routing only (10.111.222.1/32): game traffic stays direct
 * - In-memory DNS cache for <1 ms repeat lookups
 * - Hedged parallel upstream queries (primary + secondary race on lag)
 * - Optional Wi-Fi Low-Latency Lock + Partial WakeLock to prevent radio sleep spikes
 */
class DnsVpnService : VpnService() {

    private data class CacheEntry(
        val response: ByteArray,
        val expiresAtMs: Long,
    )

    companion object {
        const val ACTION_START = "com.pingdns.app.START"
        const val ACTION_STOP = "com.pingdns.app.STOP"
        const val EXTRA_NAME = "dns_name"
        const val EXTRA_PRIMARY = "dns_primary"
        const val EXTRA_SECONDARY = "dns_secondary"
        const val EXTRA_LOW_LATENCY = "low_latency_mode"

        private const val CHANNEL_ID = "pingdns_vpn"
        private const val NOTIFICATION_ID = 1001
        private const val VIRTUAL_DNS_IP = "10.111.222.1"
        private const val CLIENT_IP = "10.111.222.2"
        private const val CACHE_TTL_MS = 180_000L // 3 minutes
        private const val MAX_CACHE_SIZE = 512
        private const val HEDGE_DELAY_MS = 140L

        private val _runningName = MutableStateFlow<String?>(null)
        val runningName: StateFlow<String?> = _runningName

        private val _runningIp = MutableStateFlow<String?>(null)
        val runningIp: StateFlow<String?> = _runningIp

        private val _cacheHits = MutableStateFlow(0L)
        val cacheHits: StateFlow<Long> = _cacheHits

        private val _lowLatencyActive = MutableStateFlow(false)
        val lowLatencyActive: StateFlow<Boolean> = _lowLatencyActive
    }

    private var vpnInterface: ParcelFileDescriptor? = null
    private val isRunning = AtomicBoolean(false)
    private var readerThread: Thread? = null
    private val workerPool = Executors.newCachedThreadPool()
    private val dnsCache = ConcurrentHashMap<String, CacheEntry>()
    private val hitCounter = AtomicLong(0L)

    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val name = intent.getStringExtra(EXTRA_NAME) ?: "Cloudflare"
                val primary = intent.getStringExtra(EXTRA_PRIMARY) ?: "1.1.1.1"
                val secondary = intent.getStringExtra(EXTRA_SECONDARY) ?: "1.0.0.1"
                val lowLatency = intent.getBooleanExtra(EXTRA_LOW_LATENCY, true)
                startVpn(name, primary, secondary, lowLatency)
                return START_STICKY
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopVpn()
        workerPool.shutdownNow()
        super.onDestroy()
    }

    private fun startVpn(
        name: String,
        primary: String,
        secondary: String,
        lowLatency: Boolean
    ) {
        stopReaderOnly()
        releaseLocks()
        dnsCache.clear()
        hitCounter.set(0L)
        _cacheHits.value = 0L

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification(name, primary, lowLatency))

        val builder = Builder()
            .setSession("PingDNS — $name")
            .setMtu(1500)
            .addAddress(CLIENT_IP, 32)
            .addDnsServer(VIRTUAL_DNS_IP)
            // Route ONLY the virtual DNS IP into TUN; game traffic goes directly!
            .addRoute(VIRTUAL_DNS_IP, 32)

        try {
            vpnInterface?.close()
            vpnInterface = builder.establish()
        } catch (_: Exception) {
            stopVpn()
            return
        }

        val pfd = vpnInterface ?: run {
            stopVpn()
            return
        }

        if (lowLatency) {
            acquireLowLatencyLocks()
        }
        _lowLatencyActive.value = lowLatency

        isRunning.set(true)
        _runningName.value = name
        _runningIp.value = primary

        readerThread = Thread({
            val input = FileInputStream(pfd.fileDescriptor)
            val output = FileOutputStream(pfd.fileDescriptor)
            val writeLock = Any()
            val packet = ByteArray(2048)

            while (isRunning.get()) {
                val length = try {
                    input.read(packet)
                } catch (_: Exception) {
                    break
                }
                if (length <= 0) continue

                val copy = packet.copyOf(length)
                workerPool.execute {
                    handlePacket(copy, primary, secondary, lowLatency, output, writeLock)
                }
            }
        }, "PingDNS-TUN").also { it.start() }
    }

    private fun acquireLowLatencyLocks() {
        try {
            val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager != null) {
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wifiManager.createWifiLock(mode, "PingDNS:LowLatencyWifi").apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        } catch (_: Exception) {
            // Safe fallback on devices restricting Wi-Fi lock
        }

        try {
            val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (powerManager != null) {
                wakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "PingDNS:DnsWakeLock"
                ).apply {
                    setReferenceCounted(false)
                    acquire(4 * 60 * 60 * 1000L) // Max 4h safety cap
                }
            }
        } catch (_: Exception) {
            // Ignore wake lock failures
        }
    }

    private fun releaseLocks() {
        try {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        } catch (_: Exception) {
        }
        wifiLock = null

        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
    }

    private fun handlePacket(
        raw: ByteArray,
        primary: String,
        secondary: String,
        lowLatency: Boolean,
        output: FileOutputStream,
        writeLock: Any
    ) {
        if (raw.size < 28) return
        val version = (raw[0].toInt() shr 4) and 0x0F
        if (version != 4) return

        val ihl = (raw[0].toInt() and 0x0F) * 4
        if (ihl < 20 || raw.size < ihl + 8) return

        val protocol = raw[9].toInt() and 0xFF
        if (protocol != 17) return // UDP only

        val srcPort = readU16(raw, ihl)
        val dstPort = readU16(raw, ihl + 2)
        val udpLen = readU16(raw, ihl + 4)
        if (dstPort != 53) return

        val dnsOffset = ihl + 8
        val dnsLen = (udpLen - 8).coerceAtMost(raw.size - dnsOffset)
        if (dnsLen < 12) return

        val dnsQuery = raw.copyOfRange(dnsOffset, dnsOffset + dnsLen)
        val cacheKey = extractCacheKey(dnsQuery)
        val now = System.currentTimeMillis()

        val dnsResp: ByteArray? = if (lowLatency && cacheKey != null) {
            val cached = dnsCache[cacheKey]
            if (cached != null && cached.expiresAtMs > now && cached.response.size >= 12) {
                val reply = cached.response.copyOf()
                // Copy requester's 2-byte transaction ID
                reply[0] = dnsQuery[0]
                reply[1] = dnsQuery[1]
                _cacheHits.value = hitCounter.incrementAndGet()
                reply
            } else {
                val fresh = resolveUpstream(dnsQuery, primary, secondary, true)
                if (fresh != null && isCacheable(fresh)) {
                    if (dnsCache.size >= MAX_CACHE_SIZE) {
                        val iterator = dnsCache.entries.iterator()
                        while (iterator.hasNext()) {
                            if (iterator.next().value.expiresAtMs <= now) {
                                iterator.remove()
                            }
                        }
                        if (dnsCache.size >= MAX_CACHE_SIZE) dnsCache.clear()
                    }
                    dnsCache[cacheKey] = CacheEntry(fresh.copyOf(), now + CACHE_TTL_MS)
                }
                fresh
            }
        } else {
            resolveUpstream(dnsQuery, primary, secondary, lowLatency)
        }

        if (dnsResp == null) return

        val respPacket = buildIpv4UdpResponse(
            srcIp = raw.copyOfRange(16, 20),
            dstIp = raw.copyOfRange(12, 16),
            srcPort = dstPort,
            dstPort = srcPort,
            payload = dnsResp
        )

        synchronized(writeLock) {
            try {
                output.write(respPacket)
            } catch (_: Exception) {
                // Interface closed
            }
        }
    }

    /**
     * Hedged parallel query: fires primary immediately; if primary hasn't replied
     * within HEDGE_DELAY_MS, fires secondary in parallel and returns the first winner.
     */
    private fun resolveUpstream(
        query: ByteArray,
        primary: String,
        secondary: String,
        hedged: Boolean
    ): ByteArray? {
        if (!hedged || primary == secondary) {
            return forwardDns(query, primary) ?: forwardDns(query, secondary)
        }

        val winner = AtomicReference<ByteArray?>(null)
        val latch = CountDownLatch(1)

        workerPool.execute {
            val res = forwardDns(query, primary, 1800)
            if (res != null && winner.compareAndSet(null, res)) {
                latch.countDown()
            }
        }

        if (latch.await(HEDGE_DELAY_MS, TimeUnit.MILLISECONDS)) {
            return winner.get()
        }

        // Primary lagged — launch backup server in parallel
        workerPool.execute {
            val res = forwardDns(query, secondary, 1800)
            if (res != null && winner.compareAndSet(null, res)) {
                latch.countDown()
            }
        }

        latch.await(1900, TimeUnit.MILLISECONDS)
        return winner.get()
    }

    private fun forwardDns(
        query: ByteArray,
        upstreamIp: String,
        timeoutMs: Int = 2000
    ): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            if (!protect(socket)) return null
            socket.soTimeout = timeoutMs
            val address = InetAddress.getByName(upstreamIp)
            socket.send(DatagramPacket(query, query.size, address, 53))
            val buf = ByteArray(1500)
            val resp = DatagramPacket(buf, buf.size)
            socket.receive(resp)
            buf.copyOf(resp.length)
        } catch (_: Exception) {
            null
        } finally {
            socket?.close()
        }
    }

    private fun extractCacheKey(query: ByteArray): String? {
        if (query.size <= 17) return null
        val sb = StringBuilder()
        var idx = 12
        while (idx < query.size) {
            val len = query[idx].toInt() and 0xFF
            if (len == 0) {
                idx += 1
                break
            }
            if (len > 63 || idx + len >= query.size) return null
            for (j in 1..len) {
                sb.append((query[idx + j].toInt() and 0xFF).toChar().lowercaseChar())
            }
            sb.append('.')
            idx += len + 1
        }
        if (idx + 4 > query.size) return null
        val qtype = readU16(query, idx)
        val qclass = readU16(query, idx + 2)
        return "$sb|$qtype|$qclass"
    }

    private fun isCacheable(response: ByteArray): Boolean {
        if (response.size < 12) return false
        val flags = readU16(response, 2)
        val rcode = flags and 0x000F
        val truncated = (flags and 0x0200) != 0
        val answerCount = readU16(response, 6)
        return rcode == 0 && !truncated && answerCount > 0
    }

    private fun buildIpv4UdpResponse(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val ipHeaderLen = 20
        val udpLen = 8 + payload.size
        val totalLen = ipHeaderLen + udpLen
        val buf = ByteArray(totalLen)

        buf[0] = 0x45
        buf[1] = 0x00
        writeU16(buf, 2, totalLen)
        writeU16(buf, 4, 0)
        writeU16(buf, 6, 0)
        buf[8] = 64
        buf[9] = 17
        System.arraycopy(srcIp, 0, buf, 12, 4)
        System.arraycopy(dstIp, 0, buf, 16, 4)
        writeU16(buf, 10, ipv4Checksum(buf, 0, ipHeaderLen))

        writeU16(buf, 20, srcPort)
        writeU16(buf, 22, dstPort)
        writeU16(buf, 24, udpLen)
        writeU16(buf, 26, 0)

        System.arraycopy(payload, 0, buf, 28, payload.size)
        return buf
    }

    private fun ipv4Checksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var i = offset
        while (i < offset + length) {
            if (i == offset + 10) {
                i += 2
                continue
            }
            val word = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            sum += word
            while (sum > 0xFFFF) {
                sum = (sum and 0xFFFF) + (sum shr 16)
            }
            i += 2
        }
        return sum.inv() and 0xFFFF
    }

    private fun readU16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun writeU16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = ((value shr 8) and 0xFF).toByte()
        data[offset + 1] = (value and 0xFF).toByte()
    }

    private fun stopReaderOnly() {
        isRunning.set(false)
        readerThread?.interrupt()
        readerThread = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
    }

    private fun stopVpn() {
        stopReaderOnly()
        releaseLocks()
        dnsCache.clear()
        _lowLatencyActive.value = false
        _runningName.value = null
        _runningIp.value = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "PingDNS",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Локальное переключение DNS и стабилизация Wi-Fi для игр"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(
        name: String,
        ip: String,
        lowLatency: Boolean
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DnsVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        val modeLabel = if (lowLatency) "Игровой режим (кэш + Wi-Fi Lock)" else "Обычный режим"
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("PingDNS активен: $name")
            .setContentText("DNS: $ip · $modeLabel")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openIntent)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    "Остановить",
                    stopIntent
                ).build()
            )
            .setOngoing(true)
            .build()
    }
}
