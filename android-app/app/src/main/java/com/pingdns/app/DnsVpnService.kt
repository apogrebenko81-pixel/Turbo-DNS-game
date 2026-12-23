package com.pingdns.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local-only DNS VPN service.
 * Only routes virtual DNS IP (10.111.222.1/32) through TUN so game packets
 * go straight to CounterFlame / other games with zero extra VPN latency.
 */
class DnsVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.pingdns.app.START"
        const val ACTION_STOP = "com.pingdns.app.STOP"
        const val EXTRA_NAME = "dns_name"
        const val EXTRA_PRIMARY = "dns_primary"
        const val EXTRA_SECONDARY = "dns_secondary"

        private const val CHANNEL_ID = "pingdns_vpn"
        private const val NOTIFICATION_ID = 1001
        private const val VIRTUAL_DNS_IP = "10.111.222.1"
        private const val CLIENT_IP = "10.111.222.2"

        private val _runningName = MutableStateFlow<String?>(null)
        val runningName: StateFlow<String?> = _runningName

        private val _runningIp = MutableStateFlow<String?>(null)
        val runningIp: StateFlow<String?> = _runningIp
    }

    private var vpnInterface: ParcelFileDescriptor? = null
    private val isRunning = AtomicBoolean(false)
    private var readerThread: Thread? = null
    private val workerPool = Executors.newCachedThreadPool()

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
                startVpn(name, primary, secondary)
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

    private fun startVpn(name: String, primary: String, secondary: String) {
        stopReaderOnly()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification(name, primary))

        val builder = Builder()
            .setSession("PingDNS — $name")
            .setMtu(1500)
            .addAddress(CLIENT_IP, 32)
            .addDnsServer(VIRTUAL_DNS_IP)
            // Route ONLY the virtual DNS IP into TUN; game traffic stays direct!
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
                    handlePacket(copy, primary, secondary, output, writeLock)
                }
            }
        }, "PingDNS-TUN").also { it.start() }
    }

    private fun handlePacket(
        raw: ByteArray,
        primary: String,
        secondary: String,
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
        if (dnsLen <= 0) return

        val dnsQuery = raw.copyOfRange(dnsOffset, dnsOffset + dnsLen)
        val dnsResp = forwardDns(dnsQuery, primary) ?: forwardDns(dnsQuery, secondary) ?: return

        // Swap source and destination IPv4 + UDP ports to build response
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

    private fun forwardDns(query: ByteArray, upstreamIp: String): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            if (!protect(socket)) return null
            socket.soTimeout = 2500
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

        // IPv4 header
        buf[0] = 0x45
        buf[1] = 0x00
        writeU16(buf, 2, totalLen)
        writeU16(buf, 4, 0)
        writeU16(buf, 6, 0)
        buf[8] = 64 // TTL
        buf[9] = 17 // UDP
        // Checksum at [10..11] filled after copy
        System.arraycopy(srcIp, 0, buf, 12, 4)
        System.arraycopy(dstIp, 0, buf, 16, 4)
        writeU16(buf, 10, ipv4Checksum(buf, 0, ipHeaderLen))

        // UDP header
        writeU16(buf, 20, srcPort)
        writeU16(buf, 22, dstPort)
        writeU16(buf, 24, udpLen)
        writeU16(buf, 26, 0) // Optional checksum for IPv4 UDP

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
                description = "Локальное переключение DNS для игр"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(name: String, ip: String): Notification {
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
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("PingDNS активен: $name")
            .setContentText("DNS: $ip · Игровой трафик идет напрямую")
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
