package com.pingdns.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.math.abs
import kotlin.random.Random

data class DnsPingStats(
    val medianMs: Int,
    val minMs: Int,
    val maxMs: Int,
    val jitterMs: Int,
    val lossPercent: Int,
) {
    /** Lower is better: balances speed, jitter stability, and spike resistance. */
    val stabilityScore: Double
        get() = medianMs * 0.55 + jitterMs * 1.4 + maxMs * 0.15 + lossPercent * 2.5
}

object DnsPingTester {
    suspend fun measureStats(
        dnsIp: String,
        domain: String,
        rounds: Int = 6,
        timeoutMs: Int = 1800
    ): DnsPingStats? = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Long>()
        val target = try {
            InetAddress.getByName(dnsIp)
        } catch (_: Exception) {
            return@withContext null
        }

        val query = buildDnsQuery(domain)
        val recvBuf = ByteArray(1500)

        // Warmup packet (ignored) to wake up radio / NAT mapping
        sendSingle(target, query.copyOf(), recvBuf, timeoutMs)

        for (i in 0 until rounds) {
            val ms = sendSingle(target, query.copyOf(), recvBuf, timeoutMs)
            if (ms != null) {
                samples.add(ms)
            }
        }

        if (samples.isEmpty()) return@withContext null

        val sorted = samples.sorted()
        val mid = sorted.size / 2
        val median = if (sorted.size % 2 == 0) {
            ((sorted[mid - 1] + sorted[mid]) / 2L).toInt()
        } else {
            sorted[mid].toInt()
        }

        var jitterSum = 0L
        if (samples.size >= 2) {
            for (i in 1 until samples.size) {
                jitterSum += abs(samples[i] - samples[i - 1])
            }
        }
        val jitter = if (samples.size >= 2) {
            (jitterSum / (samples.size - 1)).toInt()
        } else {
            0
        }

        val lossPercent = (((rounds - samples.size).toDouble() / rounds) * 100).toInt()

        DnsPingStats(
            medianMs = median,
            minMs = sorted.first().toInt(),
            maxMs = sorted.last().toInt(),
            jitterMs = jitter,
            lossPercent = lossPercent,
        )
    }

    private fun sendSingle(
        target: InetAddress,
        query: ByteArray,
        recvBuf: ByteArray,
        timeoutMs: Int
    ): Long? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            socket.soTimeout = timeoutMs
            val reqId = Random.nextInt(0, 65535)
            query[0] = ((reqId shr 8) and 0xFF).toByte()
            query[1] = (reqId and 0xFF).toByte()

            val outPacket = DatagramPacket(query, query.size, target, 53)
            val inPacket = DatagramPacket(recvBuf, recvBuf.size)

            val start = System.nanoTime()
            socket.send(outPacket)
            socket.receive(inPacket)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000L
            if (inPacket.length >= 12) elapsedMs.coerceAtLeast(1L) else null
        } catch (_: Exception) {
            null
        } finally {
            socket?.close()
        }
    }

    private fun buildDnsQuery(domain: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x00, 0x00, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        domain.trim().split(".").filter { it.isNotEmpty() }.forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0x00)
        out.write(byteArrayOf(0x00, 0x01))
        out.write(byteArrayOf(0x00, 0x01))
        return out.toByteArray()
    }
}
