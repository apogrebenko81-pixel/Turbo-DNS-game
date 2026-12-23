package com.pingdns.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import kotlin.random.Random

object DnsPingTester {
    suspend fun measureMedianMs(
        dnsIp: String,
        domain: String,
        rounds: Int = 4,
        timeoutMs: Int = 2000
    ): Int? = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Long>()
        val target = try {
            InetAddress.getByName(dnsIp)
        } catch (_: Exception) {
            return@withContext null
        }

        val query = buildDnsQuery(domain)
        val recvBuf = ByteArray(1500)

        for (i in 0 until rounds) {
            var socket: DatagramSocket? = null
            try {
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
                if (inPacket.length >= 12) {
                    samples.add(elapsedMs.coerceAtLeast(1L))
                }
            } catch (_: Exception) {
                // Skip failed round
            } finally {
                socket?.close()
            }
        }

        if (samples.isEmpty()) return@withContext null
        samples.sort()
        val mid = samples.size / 2
        if (samples.size % 2 == 0) {
            ((samples[mid - 1] + samples[mid]) / 2L).toInt()
        } else {
            samples[mid].toInt()
        }
    }

    private fun buildDnsQuery(domain: String): ByteArray {
        val out = ByteArrayOutputStream()
        // Header: ID (2), Flags RD=1 (2), QDCOUNT=1 (2), ANCOUNT/NSCOUNT/ARCOUNT=0 (6)
        out.write(byteArrayOf(0x00, 0x00, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        domain.trim().split(".").filter { it.isNotEmpty() }.forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0x00) // End of QNAME
        out.write(byteArrayOf(0x00, 0x01)) // QTYPE = A
        out.write(byteArrayOf(0x00, 0x01)) // QCLASS = IN
        return out.toByteArray()
    }
}
