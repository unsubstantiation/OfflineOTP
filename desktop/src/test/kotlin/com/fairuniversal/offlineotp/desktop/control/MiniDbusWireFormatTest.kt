/*
 * Copyright (c) 2026 unsubstantiation (fairuniversal.com)
 *
 * The MiniDbus wire format against an independent, spec-correct reader: a mock daemon on a
 * Unix socket that parses every message the client sends with its own D-Bus parser (built from
 * the specification, not from the client's code) and answers with hand-built standard replies.
 *
 * This pins the one thing a real daemon demands and a permissive local check cannot see: a
 * variant's signature is a single byte, and a header field is struct(byte code, variant). The
 * client used to speak a dialect where the signature travelled as a length-prefixed string, so
 * every call against a real daemon (fprintd on the system bus) failed and the fingerprint
 * quick-unlock reported itself unavailable on every Linux desktop.
 */
package com.fairuniversal.offlineotp.desktop.control

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList

class MiniDbusWireFormatTest {

    /** One message the mock daemon parsed off the wire, in the standard D-Bus shape. */
    private class ParsedMessage(
        val type: Int,
        val serial: Int,
        val fields: Map<Int, String>,
        val signature: String,
        val values: List<Any?>
    )

    @Test
    fun clientSpeaksTheStandardWireFormatAgainstARealDaemon() {
        val dir = Files.createTempDirectory("offlineotp-dbus-wire-").toFile()
        val socketPath = dir.resolve("bus.socket")
        val server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
        server.bind(UnixDomainSocketAddress.of(socketPath.toPath()))
        try {
            val requests = CopyOnWriteArrayList<ParsedMessage>()
            val daemon = Thread { serveMockDaemon(server.accept(), requests) }
            daemon.isDaemon = true
            daemon.start()

            val connection = SocketDBusConnection.connect(socketPath.toPath().toString(), 7100)
            try {
                // The connect handshake itself is a method call the mock answers.
                val device = connection.call("org.freedesktop.Fprint", "/org/freedesktop/Fprint/Manager",
                    "org.freedesktop.Fprint.Manager", "DefaultDevice", "")
                assertEquals("/org/freedesktop/Fprint/Device/1", device.values.single())

                // A body carrying a variant: the struct(byte signature, value) shape both ways.
                val echo = connection.call("org.example.Test", "/org/example/Test", "org.example.Test",
                    "Echo", "sv", listOf("hello", DBusVariant("s", "world")))
                assertEquals("reply", echo.values[0])
                assertEquals("echo", (echo.values[1] as DBusVariant).value)
            } finally {
                connection.close()
            }
            daemon.join(5_000)

            // The mock parsed the client's messages with an independent standard parser: the
            // destination, path, interface, member and body must have arrived in the standard form.
            assertEquals(3, requests.size) // Hello, DefaultDevice, Echo
            val hello = requests.first()
            assertEquals(1, hello.type) // method call
            assertEquals("org.freedesktop.DBus", hello.fields[6])
            assertEquals("/org/freedesktop/DBus", hello.fields[1])
            assertEquals("Hello", hello.fields[3])
            val defaultDevice = requests[1]
            assertEquals("org.freedesktop.Fprint", defaultDevice.fields[6])
            assertEquals("/org/freedesktop/Fprint/Manager", defaultDevice.fields[1])
            assertEquals("org.freedesktop.Fprint.Manager", defaultDevice.fields[2])
            assertEquals("DefaultDevice", defaultDevice.fields[3])
            assertEquals("", defaultDevice.signature)
            val echo = requests[2]
            assertEquals("sv", echo.signature)
            assertEquals("hello", echo.values[0])
            assertEquals("world", echo.values[1])
        } finally {
            runCatching { server.close() }
        }
    }

    /** The mock daemon: auth, then answer each method call with a standard method-return. */
    private fun serveMockDaemon(socket: SocketChannel, requests: CopyOnWriteArrayList<ParsedMessage>) {
        try {
            val auth = readLine(socket)
            check(auth.contains("AUTH EXTERNAL")) { "unexpected auth line: $auth" }
            writeAll(socket, "OK\r\n".toByteArray(Charsets.US_ASCII))
            check(readLine(socket) == "BEGIN") { "expected BEGIN" }
            while (true) {
                val message = parseMockMessage(socket)
                requests.add(message)
                if (message.type != 1) continue // only method calls are answered
                when (message.fields[3]) {
                    "Hello" -> reply(socket, message.serial, "/org/freedesktop/DBus",
                        "org.freedesktop.DBus", "Hello", "", emptyList())
                    "DefaultDevice" -> reply(socket, message.serial, message.fields.getValue(1),
                        message.fields.getValue(2), "DefaultDevice", "s",
                        listOf("/org/freedesktop/Fprint/Device/1"))
                    "Echo" -> reply(socket, message.serial, message.fields.getValue(1),
                        message.fields.getValue(2), "Echo", "sv",
                        listOf("reply", DBusVariant("s", "echo")))
                    else -> throw IllegalStateException("mock: unexpected member ${message.fields[3]}")
                }
            }
        } catch (_: Exception) {
            // The client closed the socket; the exchange is over.
        } finally {
            runCatching { socket.close() }
        }
    }

    /** An independent D-Bus message parser, written from the specification. */
    private fun parseMockMessage(socket: SocketChannel): ParsedMessage {
        val prefix = readExact(socket, 16)
        check(prefix[0] == 'l'.code.toByte()) { "not a little-endian message" }
        val type = prefix[1].toInt()
        val bodyLength = u32le(prefix, 4)
        val serial = u32le(prefix, 8)
        val headerLength = u32le(prefix, 12)
        val header = readExact(socket, headerLength)
        val bodyStart = 16 + headerLength + ((8 - (16 + headerLength) % 8) % 8)
        if (bodyStart > 16 + headerLength) readExact(socket, bodyStart - (16 + headerLength))
        val body = if (bodyLength > 0) readExact(socket, bodyLength) else ByteArray(0)

        // Header fields: struct(byte code, variant), the variant's signature a single byte.
        val fields = mutableMapOf<Int, String>()
        var pos = 0
        while (pos < headerLength) {
            pos += (8 - pos % 8) % 8
            if (pos >= headerLength) break
            val code = header[pos].toInt() and 0xFF
            pos++
            pos += (4 - pos % 4) % 4
            val signature = header[pos].toInt() and 0xFF
            pos++
            pos += (4 - pos % 4) % 4
            val length = u32le(header, pos)
            pos += 4
            val value = String(header, pos, length, Charsets.UTF_8)
            pos += length
            pos++ // the string's NUL
            fields[code] = value
        }
        val signature = fields[8] ?: ""
        return ParsedMessage(type, serial, fields, signature, mockDecodeBody(signature, body, bodyStart))
    }

    /** The mock's body decoder for the two request shapes the test sends. */
    private fun mockDecodeBody(signature: String, body: ByteArray, base: Int): List<Any?> = when (signature) {
        "" -> emptyList()
        "sv" -> {
            val reader = MockBodyReader(body, base)
            reader.align(4) // first argument: a string
            val first = reader.string()
            reader.align(4) // the variant
            check(reader.u8() == 's'.code) { "variant signature must be a single byte" }
            reader.align(4) // the variant's value
            val second = reader.string()
            listOf(first, second)
        }
        else -> throw IllegalArgumentException("mock: unsupported request signature '$signature'")
    }

    private class MockBodyReader(private val bytes: ByteArray, private val base: Int) {
        var pos = 0
        fun align(alignment: Int) { pos += (alignment - (base + pos) % alignment) % alignment }
        fun u8(): Int {
            check(pos < bytes.size) { "unexpected end" }
            return bytes[pos++].toInt() and 0xFF
        }
        fun string(): String {
            val length = u32le(bytes, pos)
            pos += 4
            check(pos + length + 1 <= bytes.size) { "unexpected end" }
            val value = String(bytes, pos, length, Charsets.UTF_8)
            pos += length + 1 // skip the NUL
            return value
        }
    }

    /** A standard method-return: header fields path/interface/member/signature, then the body. */
    private fun reply(
        socket: SocketChannel, serial: Int, path: String, iface: String, member: String,
        signature: String, values: List<Any?>
    ) {
        val body = buildBody(signature, values)
        val header = buildHeader(path, iface, member, signature)
        writeAll(socket, buildMessage(2, serial, header, body))
    }

    private fun buildHeader(path: String, iface: String, member: String, signature: String): ByteArray {
        val out = ByteArrayOutputStream()
        fun field(code: Int, value: String) {
            repeat((8 - out.size() % 8) % 8) { out.write(0) }
            out.write(code)
            repeat(3) { out.write(0) }
            out.write('s'.code)
            repeat(3) { out.write(0) }
            val bytes = value.toByteArray(Charsets.UTF_8)
            out.write(bytes.size and 0xFF)
            out.write((bytes.size shr 8) and 0xFF)
            out.write((bytes.size shr 16) and 0xFF)
            out.write((bytes.size shr 24) and 0xFF)
            out.write(bytes)
            out.write(0)
        }
        field(1, path)
        field(2, iface)
        field(3, member)
        field(8, signature)
        return out.toByteArray()
    }

    private fun buildBody(signature: String, values: List<Any?>): ByteArray {
        val out = ByteArrayOutputStream()
        fun pad(alignment: Int) { repeat((alignment - out.size() % alignment) % alignment) { out.write(0) } }
        fun u32(value: Int) {
            out.write(value and 0xFF)
            out.write((value shr 8) and 0xFF)
            out.write((value shr 16) and 0xFF)
            out.write((value shr 24) and 0xFF)
        }
        fun str(value: String) {
            pad(4)
            val bytes = value.toByteArray(Charsets.UTF_8)
            u32(bytes.size)
            out.write(bytes)
            out.write(0)
        }
        when (signature) {
            "" -> Unit // no body
            "s" -> str(values[0] as String)
            "sv" -> {
                str(values[0] as String)
                pad(4) // the variant
                out.write('s'.code)
                pad(4) // the variant's value
                str((values[1] as DBusVariant).value as String)
            }
            else -> throw IllegalArgumentException("mock: unsupported reply signature '$signature'")
        }
        return out.toByteArray()
    }

    private fun buildMessage(type: Int, serial: Int, header: ByteArray, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write('l'.code)
        out.write(type)
        out.write(0)
        out.write(1)
        fun u32(value: Int) {
            out.write(value and 0xFF)
            out.write((value shr 8) and 0xFF)
            out.write((value shr 16) and 0xFF)
            out.write((value shr 24) and 0xFF)
        }
        u32(body.size)
        u32(serial)
        u32(header.size)
        out.write(header)
        repeat((8 - out.size() % 8) % 8) { out.write(0) }
        out.write(body)
        return out.toByteArray()
    }

    private fun readLine(socket: SocketChannel): String {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = readByte(socket)
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
        }
        return out.toString(Charsets.US_ASCII)
    }

    private fun readByte(socket: SocketChannel): Int {
        val buffer = ByteBuffer.allocate(1)
        while (buffer.hasRemaining()) {
            if (socket.read(buffer) < 0) throw EOFException()
        }
        return buffer.get(0).toInt() and 0xFF
    }

    private fun readExact(socket: SocketChannel, count: Int): ByteArray {
        val buffer = ByteBuffer.allocate(count)
        while (buffer.hasRemaining()) {
            if (socket.read(buffer) < 0) throw EOFException()
        }
        return buffer.array()
    }

    private fun writeAll(socket: SocketChannel, bytes: ByteArray) {
        val buffer = ByteBuffer.wrap(bytes)
        while (buffer.hasRemaining()) socket.write(buffer)
    }

}

private fun u32le(bytes: ByteArray, at: Int): Int =
    (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8) or
        ((bytes[at + 2].toInt() and 0xFF) shl 16) or ((bytes[at + 3].toInt() and 0xFF) shl 24)
