package com.ashish.braviaremote.protocol

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/**
 * Minimal proto3 wire-format encoder/decoder + base-128 varint length-delimited framing
 * used by the Android TV Remote v2 protocol on TLS ports 6466 (remote) and 6467 (pairing).
 */
object ProtoWire {
    const val WIRE_VARINT = 0
    const val WIRE_FIXED64 = 1
    const val WIRE_BYTES = 2
    const val WIRE_FIXED32 = 5
    private const val MAX_FRAME_SIZE = 1 shl 20 // 1 MiB safety limit

    class Field(
        val num: Int,
        val wire: Int,
        val varint: Long = 0L,
        val bytes: ByteArray = ByteArray(0),
    ) {
        fun asString(): String = bytes.toString(Charsets.UTF_8)
        fun asInt(): Int = varint.toInt()
        fun asBool(): Boolean = varint != 0L
    }

    class Encoder {
        private val out = ByteArrayOutputStream()

        fun varint(fieldNum: Int, value: Long): Encoder {
            writeRawVarint(out, ((fieldNum.toLong() shl 3) or WIRE_VARINT.toLong()))
            writeRawVarint(out, value)
            return this
        }

        fun int32(fieldNum: Int, value: Int): Encoder =
            varint(fieldNum, value.toLong() and 0xFFFF_FFFFL)

        fun bool(fieldNum: Int, value: Boolean): Encoder =
            varint(fieldNum, if (value) 1L else 0L)

        fun rawBytes(fieldNum: Int, data: ByteArray): Encoder {
            writeRawVarint(out, ((fieldNum.toLong() shl 3) or WIRE_BYTES.toLong()))
            writeRawVarint(out, data.size.toLong())
            out.write(data)
            return this
        }

        fun string(fieldNum: Int, value: String): Encoder =
            rawBytes(fieldNum, value.toByteArray(Charsets.UTF_8))

        fun message(fieldNum: Int, payload: ByteArray): Encoder =
            rawBytes(fieldNum, payload)

        fun toByteArray(): ByteArray = out.toByteArray()
    }

    private fun writeRawVarint(out: OutputStream, value: Long) {
        var v = value
        while ((v and 0x7FL.inv()) != 0L) {
            out.write(((v and 0x7FL) or 0x80L).toInt())
            v = v ushr 7
        }
        out.write((v and 0x7FL).toInt())
    }

    private fun readVarintFromArray(data: ByteArray, start: Int): Pair<Long, Int> {
        var pos = start
        var result = 0L
        var shift = 0
        while (shift < 64) {
            if (pos >= data.size) error("protobuf: truncated varint")
            val b = data[pos++].toInt() and 0xFF
            result = result or ((b.toLong() and 0x7FL) shl shift)
            if ((b and 0x80) == 0) return result to pos
            shift += 7
        }
        error("protobuf: varint overflow")
    }

    fun decode(data: ByteArray): List<Field> {
        val fields = ArrayList<Field>()
        var pos = 0
        while (pos < data.size) {
            val (tag, afterTag) = readVarintFromArray(data, pos)
            pos = afterTag
            val num = (tag ushr 3).toInt()
            val wire = (tag and 0x07L).toInt()
            when (wire) {
                WIRE_VARINT -> {
                    val (v, next) = readVarintFromArray(data, pos)
                    pos = next
                    fields.add(Field(num = num, wire = wire, varint = v))
                }
                WIRE_BYTES -> {
                    val (lenLong, afterLen) = readVarintFromArray(data, pos)
                    val len = lenLong.toInt()
                    if (len < 0 || afterLen + len > data.size) {
                        error("protobuf: truncated bytes field $num")
                    }
                    val slice = data.copyOfRange(afterLen, afterLen + len)
                    pos = afterLen + len
                    fields.add(Field(num = num, wire = wire, bytes = slice))
                }
                WIRE_FIXED64 -> {
                    if (pos + 8 > data.size) error("protobuf: truncated fixed64 field $num")
                    pos += 8
                    fields.add(Field(num = num, wire = wire))
                }
                WIRE_FIXED32 -> {
                    if (pos + 4 > data.size) error("protobuf: truncated fixed32 field $num")
                    pos += 4
                    fields.add(Field(num = num, wire = wire))
                }
                else -> error("protobuf: unsupported wire type $wire for field $num")
            }
        }
        return fields
    }

    fun List<Field>.find(num: Int): Field? = firstOrNull { it.num == num }

    fun writeFrame(out: OutputStream, payload: ByteArray) {
        val buf = ByteArrayOutputStream(payload.size + 5)
        writeRawVarint(buf, payload.size.toLong())
        buf.write(payload)
        out.write(buf.toByteArray())
        out.flush()
    }

    fun readFrame(input: InputStream): ByteArray {
        var length = 0L
        var shift = 0
        while (shift < 64) {
            val b = input.read()
            if (b < 0) throw EOFException("stream closed")
            length = length or ((b.toLong() and 0x7FL) shl shift)
            if ((b and 0x80) == 0) {
                if (length < 0 || length > MAX_FRAME_SIZE) {
                    error("frame size out of bounds: $length")
                }
                val buf = ByteArray(length.toInt())
                var read = 0
                while (read < buf.size) {
                    val n = input.read(buf, read, buf.size - read)
                    if (n < 0) throw EOFException("truncated frame")
                    read += n
                }
                return buf
            }
            shift += 7
        }
        error("frame length varint overflow")
    }
}
