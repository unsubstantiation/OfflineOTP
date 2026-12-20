package com.fairuniversal.offlineotp.Utilities

import java.io.ByteArrayOutputStream

/**
 * Minimal protobuf writer for the Google Authenticator migration wire format, shared by the
 * :jvm-adapters and :desktop importer tests through this module's test fixtures — both suites build the
 * same bytes for the same importer.
 */
object MigrationProtobuf {
    fun fieldBytes(field: Int, bytes: ByteArray): ByteArray =
        varint((field * 8 + 2).toLong()) + varint(bytes.size.toLong()) + bytes

    fun fieldVarint(field: Int, value: Long): ByteArray =
        varint((field * 8).toLong()) + varint(value)

    fun varint(input: Long): ByteArray {
        var value = input
        val out = ByteArrayOutputStream()
        do {
            val next = (value and 0x7f).toInt()
            value = value ushr 7
            out.write(if (value == 0L) next else next or 0x80)
        } while (value != 0L)
        return out.toByteArray()
    }
}
