package com.ashish.braviaremote.protocol

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Sends a standard 102-byte Wake-on-LAN magic packet (6x 0xFF + 16x MAC) over UDP
 * to wake the Sony BRAVIA TV when it is in deep standby.
 */
object WakeOnLan {
    fun parseMac(raw: String): ByteArray {
        val clean = raw.trim().replace(":", "").replace("-", "").replace(".", "")
        require(clean.length == 12 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            "Invalid MAC address: $raw"
        }
        return ByteArray(6) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun subnetBroadcast(host: String): String {
        val parts = host.trim().split('.')
        return if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}.255" else "255.255.255.255"
    }

    fun send(macAddress: String, host: String = "192.168.1.3"): Result<Unit> = runCatching {
        val macBytes = parseMac(macAddress)
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) packet[i] = 0xFF.toByte()
        for (i in 0 until 16) {
            System.arraycopy(macBytes, 0, packet, 6 + i * 6, 6)
        }

        val targets = listOf("255.255.255.255", subnetBroadcast(host)).distinct()
        val ports = intArrayOf(9, 7)

        DatagramSocket().use { sock ->
            sock.broadcast = true
            for (target in targets) {
                val addr = InetAddress.getByName(target)
                for (port in ports) {
                    val dp = DatagramPacket(packet, packet.size, addr, port)
                    repeat(2) { sock.send(dp) }
                }
            }
        }
    }
}
