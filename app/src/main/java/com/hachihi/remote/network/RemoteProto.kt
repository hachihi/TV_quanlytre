package com.hachihi.remote.network

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream

/**
 * Compact protobuf wire-format codec for Android TV Remote v2 (Polo pairing & RemoteMessage).
 */
object RemoteProto {

    class ProtoWriter {
        private val out = ByteArrayOutputStream()

        fun writeVarint(v: Long) {
            var value = v
            while ((value and -128L) != 0L) {
                out.write(((value and 0x7FL) or 0x80L).toInt())
                value = value ushr 7
            }
            out.write((value and 0x7FL).toInt())
        }

        fun writeTag(fieldNumber: Int, wireType: Int) {
            writeVarint(((fieldNumber shl 3) or wireType).toLong())
        }

        fun writeVarintField(fieldNumber: Int, value: Long) {
            writeTag(fieldNumber, 0)
            writeVarint(value)
        }

        fun writeIntField(fieldNumber: Int, value: Int) = writeVarintField(fieldNumber, value.toLong())

        fun writeBoolField(fieldNumber: Int, value: Boolean) = writeVarintField(fieldNumber, if (value) 1L else 0L)

        fun writeBytesField(fieldNumber: Int, bytes: ByteArray) {
            writeTag(fieldNumber, 2)
            writeVarint(bytes.size.toLong())
            out.write(bytes)
        }

        fun writeStringField(fieldNumber: Int, value: String) =
            writeBytesField(fieldNumber, value.toByteArray(Charsets.UTF_8))

        fun writeMessageField(fieldNumber: Int, block: ProtoWriter.() -> Unit) {
            val nested = ProtoWriter().apply(block).toByteArray()
            writeBytesField(fieldNumber, nested)
        }

        fun toByteArray(): ByteArray = out.toByteArray()
    }

    data class Field(val number: Int, val wireType: Int, val varint: Long = 0L, val bytes: ByteArray = ByteArray(0)) {
        fun asString(): String = bytes.toString(Charsets.UTF_8)
        fun asMessage(): List<Field> = parseFields(bytes)
    }

    fun parseFields(data: ByteArray): List<Field> {
        val result = mutableListOf<Field>()
        var pos = 0
        fun readVarint(): Long {
            var shift = 0
            var res = 0L
            while (pos < data.size && shift < 64) {
                val b = data[pos++].toInt() and 0xFF
                res = res or ((b.toLong() and 0x7FL) shl shift)
                if ((b and 0x80) == 0) return res
                shift += 7
            }
            return res
        }
        while (pos < data.size) {
            val tag = readVarint()
            val fieldNum = (tag ushr 3).toInt()
            val wireType = (tag and 0x7L).toInt()
            when (wireType) {
                0 -> result.add(Field(fieldNum, 0, varint = readVarint()))
                1 -> {
                    pos = (pos + 8).coerceAtMost(data.size)
                }
                2 -> {
                    val len = readVarint().toInt().coerceAtLeast(0)
                    val end = (pos + len).coerceAtMost(data.size)
                    val slice = data.copyOfRange(pos, end)
                    pos = end
                    result.add(Field(fieldNum, 2, bytes = slice))
                }
                5 -> {
                    pos = (pos + 4).coerceAtMost(data.size)
                }
                else -> break
            }
        }
        return result
    }

    fun writeFramedMessage(out: OutputStream, payload: ByteArray) {
        val lenBuf = ByteArrayOutputStream()
        var value = payload.size
        while ((value and -128) != 0) {
            lenBuf.write((value and 0x7F) or 0x80)
            value = value ushr 7
        }
        lenBuf.write(value and 0x7F)
        out.write(lenBuf.toByteArray())
        out.write(payload)
        out.flush()
    }

    fun readFramedMessage(input: InputStream): ByteArray {
        var len = 0
        var shift = 0
        while (true) {
            val b = input.read()
            if (b == -1) throw EOFException("Stream closed")
            len = len or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) break
            shift += 7
            if (shift > 28) throw IllegalStateException("Varint too large")
        }
        if (len < 0 || len > 1_048_576) throw IllegalStateException("Invalid frame size: $len")
        val buf = ByteArray(len)
        var read = 0
        while (read < len) {
            val n = input.read(buf, read, len - read)
            if (n == -1) throw EOFException("Unexpected EOF")
            read += n
        }
        return buf
    }

    // ---- Polo Pairing Protocol messages (port 6467) ----
    fun buildPairingRequest(clientName: String, serviceName: String = "androidtvremote2"): ByteArray =
        ProtoWriter().apply {
            writeIntField(1, 2) // protocol_version = 2
            writeIntField(2, 200) // STATUS_OK
            writeMessageField(10) { // pairing_request
                writeStringField(1, serviceName)
                writeStringField(2, clientName)
            }
        }.toByteArray()

    fun buildPairingOption(): ByteArray =
        ProtoWriter().apply {
            writeIntField(1, 2)
            writeIntField(2, 200)
            writeMessageField(20) { // pairing_option
                writeMessageField(1) { // input_encodings
                    writeIntField(1, 3) // ENCODING_TYPE_HEXADECIMAL
                    writeIntField(2, 6) // symbol_length = 6
                }
                writeIntField(3, 1) // preferred_role = ROLE_TYPE_INPUT
            }
        }.toByteArray()

    fun buildPairingConfiguration(): ByteArray =
        ProtoWriter().apply {
            writeIntField(1, 2)
            writeIntField(2, 200)
            writeMessageField(30) { // pairing_configuration
                writeMessageField(1) { // encoding
                    writeIntField(1, 3) // HEXADECIMAL
                    writeIntField(2, 6)
                }
                writeIntField(2, 1) // ROLE_TYPE_INPUT
            }
        }.toByteArray()

    fun buildPairingSecret(secretHash: ByteArray): ByteArray =
        ProtoWriter().apply {
            writeIntField(1, 2)
            writeIntField(2, 200)
            writeMessageField(40) { // pairing_secret
                writeBytesField(1, secretHash)
            }
        }.toByteArray()

    // ---- Remote v2 Control Protocol messages (port 6466) ----
    fun buildRemoteConfigure(model: String = "Android Phone", vendor: String = "HACHIHI", appName: String = "hachihi.vn Remote"): ByteArray =
        ProtoWriter().apply {
            writeMessageField(1) { // remote_configure
                writeIntField(1, 622) // code1
                writeMessageField(2) { // device_info
                    writeStringField(1, model)
                    writeStringField(2, vendor)
                    writeIntField(3, 1)
                    writeStringField(4, "14")
                    writeStringField(5, appName)
                    writeStringField(6, "2.4.7")
                }
            }
        }.toByteArray()

    fun buildRemoteSetActive(features: Int = 622): ByteArray =
        ProtoWriter().apply {
            writeMessageField(2) { // remote_set_active
                writeIntField(1, features)
            }
        }.toByteArray()

    fun buildRemotePingResponse(val1: Int): ByteArray =
        ProtoWriter().apply {
            writeMessageField(9) { // remote_ping_response
                writeIntField(1, val1)
            }
        }.toByteArray()

    fun buildKeyInject(keyCode: Int, direction: Int = 3): ByteArray =
        // direction: 1=START_LONG, 2=END_LONG, 3=SHORT
        ProtoWriter().apply {
            writeMessageField(10) { // remote_key_inject
                writeIntField(1, keyCode)
                writeIntField(2, direction)
            }
        }.toByteArray()

    fun buildAppLinkLaunch(url: String): ByteArray =
        ProtoWriter().apply {
            writeMessageField(90) { // remote_app_link_launch_request
                writeStringField(1, url)
            }
        }.toByteArray()

    fun buildImeBatchEdit(text: String): ByteArray =
        ProtoWriter().apply {
            writeMessageField(20) { // remote_ime_batch_edit
                writeIntField(1, 0)
                writeIntField(2, 0)
                writeMessageField(3) { // edit_info
                    writeIntField(1, 1) // insert
                    writeMessageField(2) { // text_field_status
                        writeIntField(1, 0)
                        writeIntField(2, text.length)
                        writeStringField(3, text)
                    }
                }
            }
        }.toByteArray()
}
