package com.fairuniversal.offlineotp.desktop.control

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.SelectionKey
import java.nio.channels.Selector
import java.nio.channels.SocketChannel
import java.nio.file.Paths
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * The smallest D-Bus client that can hold the conversations this app needs (fprintd verification,
 * the Secret Service), over a Unix socket with no third-party code: EXTERNAL auth, method calls
 * matched by serial, and signal delivery on a reader thread. Only little-endian messages are
 * spoken, which is every Linux desktop this will ever meet.
 *
 * Values cross the boundary as plain Kotlin shapes: [String] for `s`/`o`, [Int] for `i`, [Long]
 * for `u`, [Boolean], [Byte], `List<Any?>` for arrays, `Map<String, Any?>` for string-keyed
 * dicts, [DBusVariant] for `v` and [DBusStruct] for `(…)`. A `call` that the daemon answers with
 * an error raises [DBusErrorException] carrying the error name; a silent daemon raises
 * [DBusTimeoutException]. Nothing here logs arguments: they can carry secrets.
 */
class DBusVariant(val signature: String, val value: Any?)

class DBusStruct(val values: List<Any?>)

class DBusErrorException(val errorName: String) : Exception("dbus error")

class DBusTimeoutException : Exception("dbus timeout")

data class DBusReply(val signature: String, val values: List<Any?>)

data class DBusSignal(val path: String, val iface: String?, val member: String,
                      val signature: String, val values: List<Any?>)

interface DBusConnection : AutoCloseable {
    fun call(destination: String, path: String, iface: String, member: String,
             signature: String, args: List<Any?> = emptyList(), timeoutMs: Long = 10_000): DBusReply

    /** Registers a signal listener; the returned function unregisters it. */
    fun addSignalListener(member: String, iface: String?,
                          handler: (DBusSignal) -> Unit): () -> Unit

    override fun close()
}

/** Signature nodes: everything the marshaller needs to pad, read and recurse. */
private sealed class Sig {
    class Basic(val c: Char) : Sig()
    class ArrayOf(val elem: Sig) : Sig()
    class StructOf(val fields: List<Sig>) : Sig()
    class DictOf(val value: Sig) : Sig()

    fun alignment(): Int = when (this) {
        is Basic -> if (c == 'y') 1 else 4
        is ArrayOf -> elem.alignment()
        is StructOf, is DictOf -> 8
    }
}

private fun parseSignature(signature: String): List<Sig> {
    var index = 0
    fun one(): Sig {
        require(index < signature.length) { "truncated signature" }
        return when (val c = signature[index++]) {
            'a' -> Sig.ArrayOf(one())
            '(' -> {
                val fields = mutableListOf<Sig>()
                while (signature[index] != ')') fields.add(one())
                index++
                Sig.StructOf(fields)
            }
            '{' -> {
                val key = one()
                val value = one()
                require(key is Sig.Basic && key.c == 's') { "only string-keyed dicts are spoken" }
                require(signature[index] == '}') { "unterminated dict" }
                index++
                Sig.DictOf(value)
            }
            else -> Sig.Basic(c)
        }
    }
    val out = mutableListOf<Sig>()
    while (index < signature.length) out.add(one())
    return out
}

private fun encodeValue(sig: Sig, value: Any?, out: java.io.ByteArrayOutputStream, base: Int) {
    fun pad(alignment: Int) {
        val at = base + out.size()
        val missing = (alignment - at % alignment) % alignment
        repeat(missing) { out.write(0) }
    }
    fun u32(v: Long) {
        out.write((v and 0xFF).toInt()); out.write(((v shr 8) and 0xFF).toInt())
        out.write(((v shr 16) and 0xFF).toInt()); out.write(((v shr 24) and 0xFF).toInt())
    }
    fun string(s: String) {
        val bytes = s.toByteArray(Charsets.UTF_8)
        u32(bytes.size.toLong()); out.write(bytes); out.write(0)
    }
    when (sig) {
        is Sig.Basic -> when (sig.c) {
            'y' -> { pad(1); out.write((value as Byte).toInt()) }
            'b' -> { pad(4); u32(if (value as Boolean) 1 else 0) }
            'i' -> { pad(4); u32((value as Int).toLong()) }
            'u' -> { pad(4); u32(value as Long) }
            's', 'o' -> { pad(4); string(value as String) }
            'v' -> {
                // variant = struct(byte signature, value): the one-byte signature, then the
                // value aligned to its own alignment (the variant's alignment is the value's).
                val variant = value as DBusVariant
                val nodes = parseSignature(variant.signature)
                require(nodes.size == 1) { "variant holds one value" }
                pad(nodes[0].alignment())
                encodeValue(Sig.Basic('y'), variant.signature.first().code.toByte(), out, base)
                encodeValue(nodes[0], variant.value, out, base)
            }
            else -> throw IllegalArgumentException("unsupported signature '${sig.c}'")
        }
        is Sig.ArrayOf -> {
            if (sig.elem is Sig.DictOf) {
                // Dict arrays arrive as maps at any nesting depth (a CreateItem's attributes
                // sit inside its properties struct), never as lists of pairs.
                @Suppress("UNCHECKED_CAST")
                encodeDictArray(value as Map<String, DBusVariant>, out, base)
                return
            }
            pad(4)
            val elements = value as List<*>
            // The array length counts every byte after its own field, initial padding included.
            val lengthAt = out.size(); u32(0)
            pad(sig.alignment())
            for (element in elements) encodeValue(sig.elem, element, out, base)
            val length = out.size() - (lengthAt + 4)
            val patched = out.toByteArray()
            patched[lengthAt] = (length and 0xFF).toByte(); patched[lengthAt + 1] = ((length shr 8) and 0xFF).toByte()
            patched[lengthAt + 2] = ((length shr 16) and 0xFF).toByte(); patched[lengthAt + 3] = ((length shr 24) and 0xFF).toByte()
            out.reset(); out.write(patched)
        }
        is Sig.StructOf -> {
            pad(8)
            val fields = value as DBusStruct
            require(fields.values.size == sig.fields.size)
            sig.fields.forEachIndexed { i, field -> encodeValue(field, fields.values[i], out, base) }
        }
        is Sig.DictOf -> {
            // One dict entry, as the dict-array encoder writes it: a struct of key and variant.
            pad(8)
            val entry = value as Pair<*, *>
            encodeValue(Sig.Basic('s'), entry.first as String, out, base)
            encodeValue(Sig.Basic('v'), entry.second as DBusVariant, out, base)
        }
    }
}

/** Encodes a dict-shaped array (`a{sv}` and friends) — the only dict form spoken here. */
private fun encodeDictArray(entries: Map<String, DBusVariant>, out: java.io.ByteArrayOutputStream, base: Int) {
    fun pad(alignment: Int) {
        val at = base + out.size()
        repeat((alignment - at % alignment) % alignment) { out.write(0) }
    }
    fun u32(v: Long) {
        out.write((v and 0xFF).toInt()); out.write(((v shr 8) and 0xFF).toInt())
        out.write(((v shr 16) and 0xFF).toInt()); out.write(((v shr 24) and 0xFF).toInt())
    }
    pad(4)
    val lengthAt = out.size(); u32(0)
    var length = 0
    for ((key, variant) in entries) {
        val before = out.size()
        encodeValue(Sig.DictOf(Sig.Basic('v')), key to variant, out, base)
        length += out.size() - before
    }
    val bytes = out.toByteArray()
    bytes[lengthAt] = (length and 0xFF).toByte(); bytes[lengthAt + 1] = ((length shr 8) and 0xFF).toByte()
    bytes[lengthAt + 2] = ((length shr 16) and 0xFF).toByte(); bytes[lengthAt + 3] = ((length shr 24) and 0xFF).toByte()
    out.reset(); out.write(bytes)
}

private fun encodeTop(signature: String, args: List<Any?>): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val nodes = parseSignature(signature)
    require(nodes.size == args.size) { "argument count does not match signature" }
    nodes.forEachIndexed { i, node ->
        val value = args[i]
        when {
            node is Sig.ArrayOf && node.elem is Sig.DictOf -> {
                @Suppress("UNCHECKED_CAST")
                encodeDictArray(value as Map<String, DBusVariant>, out, 0)
            }
            else -> encodeValue(node, value, out, 0)
        }
    }
    return out.toByteArray()
}

private class Reader(private val bytes: ByteArray, private val base: Int) {
    var pos = 0
    fun remaining() = bytes.size - pos
    fun align(alignment: Int) { pos += (alignment - (base + pos) % alignment) % alignment }
    fun u8(): Int { require(pos < bytes.size) { "unexpected end" }; return bytes[pos++].toInt() and 0xFF }
    fun u16(): Int = u8() or (u8() shl 8)
    fun u32(): Long = u8().toLong() or (u8().toLong() shl 8) or (u8().toLong() shl 16) or (u8().toLong() shl 24)
    fun bytes(n: Int): ByteArray { require(pos + n <= bytes.size) { "unexpected end" }; val r = bytes.copyOfRange(pos, pos + n); pos += n; return r }
    fun string(): String { val len = u32().toInt(); val s = String(bytes(len), Charsets.UTF_8); u8(); return s }

    fun value(sig: Sig): Any? = when (sig) {
        is Sig.Basic -> {
            align(sig.alignment())
            when (sig.c) {
                'y' -> u8().toByte()
                'b' -> u32() != 0L
                'i' -> u32().toInt()
                'u' -> u32()
                's', 'o' -> string()
                'v' -> variant()
                else -> throw IllegalArgumentException("unsupported signature '${sig.c}'")
            }
        }
        is Sig.ArrayOf -> {
            align(4)
            val length = u32().toInt()
            val end = pos + length
            align(sig.elem.alignment())
            val out = mutableListOf<Any?>()
            if (sig.elem is Sig.DictOf) {
                while (pos < end) out.add(value(sig.elem))
            } else {
                while (pos < end) out.add(value(sig.elem))
            }
            pos = end
            out
        }
        is Sig.StructOf -> {
            align(8)
            DBusStruct(sig.fields.map { value(it) })
        }
        is Sig.DictOf -> {
            align(8)
            val key = value(Sig.Basic('s')) as String
            val entry = value(sig.value)
            key to entry
        }
    }

    fun variant(): DBusVariant {
        align(4)
        // A variant's signature is a single byte, not a length-prefixed string.
        val signature = u8().toChar()
        val nodes = parseSignature(signature.toString())
        require(nodes.size == 1) { "variant holds one value" }
        return DBusVariant(signature.toString(), value(nodes[0]))
    }
}

private fun decodeTop(signature: String, bytes: ByteArray, base: Int): List<Any?> {
    if (signature.isEmpty()) return emptyList()
    val reader = Reader(bytes, base)
    return parseSignature(signature).map { node ->
        val decoded = reader.value(node)
        if (node is Sig.ArrayOf && node.elem is Sig.DictOf) {
            @Suppress("UNCHECKED_CAST")
            val entries = decoded as List<Pair<String, Any?>>
            entries.toMap()
        } else decoded
    }
}

private fun readExact(input: InputStream, count: Int): ByteArray {
    val buffer = ByteArray(count)
    var at = 0
    while (at < count) {
        val read = input.read(buffer, at, count - at)
        if (read < 0) throw EOFException()
        at += read
    }
    return buffer
}

/**
 * An [InputStream] over a [SocketChannel]'s read side, in blocking mode. A Unix-domain channel
 * has no [java.net.Socket] adapter, so the byte flow is driven straight through NIO buffers.
 */
private class ChannelInputStream(private val channel: SocketChannel) : InputStream() {
    private val buffer = ByteBuffer.allocate(1)

    override fun read(): Int {
        buffer.clear()
        while (buffer.hasRemaining()) {
            if (channel.read(buffer) < 0) return -1
        }
        return buffer.get(0).toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        var read = 0
        while (read < len) {
            val chunk = channel.read(ByteBuffer.wrap(b, off + read, len - read))
            if (chunk < 0) return if (read > 0) read else -1
            read += chunk
        }
        return read
    }
}

/** An [OutputStream] over a [SocketChannel]'s write side, in blocking mode. */
private class ChannelOutputStream(private val channel: SocketChannel) : OutputStream() {
    override fun write(b: Int) {
        val buffer = ByteBuffer.allocate(1)
        buffer.put((b and 0xFF).toByte())
        buffer.flip()
        while (buffer.hasRemaining()) channel.write(buffer)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        val buffer = ByteBuffer.wrap(b, off, len)
        while (buffer.hasRemaining()) channel.write(buffer)
    }

    override fun flush() { /* a Unix-domain channel has no buffered write layer */ }
    override fun close() { channel.close() }
}

/**
 * One Unix-socket connection with EXTERNAL auth. Construction connects and says Hello; every
 * failure before that (no socket, refused auth, a bus that never answers) is an [IOException] the
 * caller turns into "not available".
 */
class SocketDBusConnection private constructor(
    private val channel: SocketChannel,
    private val input: InputStream,
    private val output: OutputStream
) : DBusConnection {

    private val pending = ConcurrentHashMap<Int, CompletableFuture<DBusReply>>()
    private val listeners = mutableListOf<Pair<String, String?>>()
    private val handlers = mutableListOf<(DBusSignal) -> Unit>()
    private val listenerLock = Any()
    private val writeLock = Any()
    @Volatile private var closed = false
    private var serial = 0
    private val readerThread: Thread

    init {
        readerThread = Thread({ readLoop() }, "offlineotp-dbus").apply { isDaemon = true }
    }

    override fun call(destination: String, path: String, iface: String, member: String,
                      signature: String, args: List<Any?>, timeoutMs: Long): DBusReply {
        check(!closed) { "connection closed" }
        val mySerial = synchronized(writeLock) { ++serial }
        val future = CompletableFuture<DBusReply>()
        pending[mySerial] = future
        try {
            val message = encodeMessage(TYPE_METHOD_CALL, mySerial, destination, path, iface, member, signature, args)
            synchronized(writeLock) { output.write(message); output.flush() }
            return future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (error: TimeoutException) {
            throw DBusTimeoutException()
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw DBusTimeoutException()
        } finally {
            pending.remove(mySerial)
        }
    }

    override fun addSignalListener(member: String, iface: String?,
                                   handler: (DBusSignal) -> Unit): () -> Unit {
        synchronized(listenerLock) { listeners.add(member to iface); handlers.add(handler) }
        // The daemon only routes broadcast signals to connections holding a matching rule, so
        // ask for this member explicitly; a refusal just means the wait times out as before.
        runCatching {
            val rule = buildString {
                append("type='signal'")
                if (iface != null) append(",interface='").append(iface).append('\'')
                append(",member='").append(member).append('\'')
            }
            call("org.freedesktop.DBus", "/org/freedesktop/DBus",
                "org.freedesktop.DBus", "AddMatch", "s", listOf(rule))
        }
        return { synchronized(listenerLock) { val i = handlers.indexOf(handler); if (i >= 0) { handlers.removeAt(i); listeners.removeAt(i) } } }
    }

    override fun close() {
        closed = true
        runCatching { channel.close() }
        pending.values.forEach { it.completeExceptionally(IOException("connection closed")) }
        pending.clear()
    }

    private fun readLoop() {
        try {
            while (!closed) {
                val signal = readMessage() ?: continue
                dispatch(signal)
            }
        } catch (_: Exception) {
            // EOF or a broken socket: pending calls fail through close() below.
        } finally {
            if (!closed) {
                closed = true
                pending.values.forEach { it.completeExceptionally(IOException("connection lost")) }
                pending.clear()
            }
        }
    }

    private class Incoming(val type: Int, val serial: Int, val fields: Map<Int, Any?>,
                           val signature: String, val values: List<Any?>)

    private fun readMessage(): Incoming? {
        val prefix = readExact(input, 16)
        require(prefix[0] == 'l'.code.toByte()) { "only little-endian messages are spoken" }
        val type = prefix[1].toInt()
        var at = 4
        fun u32(): Long {
            var v = 0L
            for (i in 0..3) v = v or ((prefix[at + i].toInt() and 0xFF).toLong() shl (8 * i))
            return v
        }
        val bodyLength = u32().toInt(); at += 4
        val messageSerial = u32().toInt(); at += 4
        val headerLength = u32().toInt()
        if (headerLength < 0 || headerLength > MAX_HEADER_BYTES || bodyLength < 0 || bodyLength > MAX_BODY_BYTES) return null
        val headerBytes = readExact(input, headerLength)
        val bodyStart = alignUp(16 + headerLength, 8)
        val padding = bodyStart - (16 + headerLength)
        if (padding > 0) readExact(input, padding)
        val body = if (bodyLength > 0) readExact(input, bodyLength) else ByteArray(0)
        val fields = mutableMapOf<Int, Any?>()
        val headerReader = Reader(headerBytes, 16)
        val headerEnd = headerLength
        while (headerReader.pos < headerEnd) {
            headerReader.align(8)
            if (headerReader.pos >= headerEnd) break
            val code = headerReader.u8()
            val variant = headerReader.variant()
            fields[code] = variant.value
        }
        val signature = fields[FIELD_SIGNATURE] as? String ?: ""
        val values = try { decodeTop(signature, body, bodyStart) } catch (_: Exception) { emptyList() }
        return Incoming(type, messageSerial, fields, signature, values)
    }

    private fun dispatch(message: Incoming) {
        when (message.type) {
            TYPE_METHOD_RETURN -> pending.remove(message.serial)?.complete(DBusReply(message.signature, message.values))
            TYPE_ERROR -> {
                val name = message.fields[FIELD_ERROR_NAME] as? String ?: "org.freedesktop.DBus.Error.Failed"
                pending.remove(message.serial)?.completeExceptionally(DBusErrorException(name))
            }
            TYPE_SIGNAL -> {
                val signal = DBusSignal(
                    path = message.fields[FIELD_PATH] as? String ?: "",
                    iface = message.fields[FIELD_INTERFACE] as? String,
                    member = message.fields[FIELD_MEMBER] as? String ?: "",
                    signature = message.signature, values = message.values)
                val snapshot = synchronized(listenerLock) { listeners.zip(handlers) }
                for ((registered, handler) in snapshot) {
                    if (registered.first == signal.member &&
                        (registered.second == null || registered.second == signal.iface)) {
                        runCatching { handler(signal) }
                    }
                }
            }
            else -> Unit
        }
    }

    private fun encodeMessage(type: Int, messageSerial: Int, destination: String?, path: String?,
                              iface: String?, member: String?, signature: String,
                              args: List<Any?>): ByteArray {
        val body = if (args.isEmpty()) ByteArray(0) else encodeTop(signature, args)
        val fields = mutableListOf<Pair<Int, Any?>>()
        path?.let { fields.add(FIELD_PATH to it) }
        iface?.let { fields.add(FIELD_INTERFACE to it) }
        member?.let { fields.add(FIELD_MEMBER to it) }
        destination?.let { fields.add(FIELD_DESTINATION to it) }
        if (signature.isNotEmpty()) fields.add(FIELD_SIGNATURE to signature)
        val headerOut = java.io.ByteArrayOutputStream()
        // Header fields sit at absolute offset 16 in the message, so padding counts from there.
        fun hpad(alignment: Int) {
            val at = 16 + headerOut.size()
            repeat((alignment - at % alignment) % alignment) { headerOut.write(0) }
        }
        fun hu32(v: Long) {
            headerOut.write((v and 0xFF).toInt()); headerOut.write(((v shr 8) and 0xFF).toInt())
            headerOut.write(((v shr 16) and 0xFF).toInt()); headerOut.write(((v shr 24) and 0xFF).toInt())
        }
        fun hstring(s: String) {
            hpad(4)
            val bytes = s.toByteArray(Charsets.UTF_8)
            hu32(bytes.size.toLong()); headerOut.write(bytes); headerOut.write(0)
        }
        for ((code, value) in fields) {
            // Each header field is a struct(byte, variant): pad to 8, the code, then the
            // variant — a struct of a one-byte signature and the string value. The signature
            // is a single byte (standard D-Bus), not a length-prefixed string.
            hpad(8)
            headerOut.write(code)
            hpad(4)
            headerOut.write('s'.code)
            hstring(value as String)
        }
        val headerFields = headerOut.toByteArray()
        val out = java.io.ByteArrayOutputStream()
        out.write('l'.code); out.write(type); out.write(0); out.write(1)
        fun u32(v: Long) {
            out.write((v and 0xFF).toInt()); out.write(((v shr 8) and 0xFF).toInt())
            out.write(((v shr 16) and 0xFF).toInt()); out.write(((v shr 24) and 0xFF).toInt())
        }
        u32(body.size.toLong()); u32(messageSerial.toLong()); u32(headerFields.size.toLong())
        out.write(headerFields)
        repeat((8 - out.size() % 8) % 8) { out.write(0) }
        out.write(body)
        return out.toByteArray()
    }

    companion object {
        private const val TYPE_METHOD_CALL = 1
        private const val TYPE_METHOD_RETURN = 2
        private const val TYPE_ERROR = 3
        private const val TYPE_SIGNAL = 4
        private const val FIELD_PATH = 1
        private const val FIELD_INTERFACE = 2
        private const val FIELD_MEMBER = 3
        private const val FIELD_ERROR_NAME = 4
        private const val FIELD_DESTINATION = 6
        private const val FIELD_SIGNATURE = 8
        private const val MAX_HEADER_BYTES = 1024 * 1024
        private const val MAX_BODY_BYTES = 16 * 1024 * 1024
        private const val AUTH_TIMEOUT_MS = 1_000L

        private fun alignUp(value: Int, alignment: Int) = value + (alignment - value % alignment) % alignment

        /** The desktop session bus address, from the environment or the conventional runtime path. */
        fun sessionBusPath(): String? {
            System.getenv("DBUS_SESSION_BUS_ADDRESS")?.let { address ->
                parseUnixPath(address)?.let { return it }
            }
            val runtime = System.getenv("XDG_RUNTIME_DIR") ?: return null
            return "$runtime/bus"
        }

        fun systemBusPath(): String = "/run/dbus/system_bus_socket"

        private fun parseUnixPath(address: String): String? {
            if (!address.startsWith("unix:")) return null
            var i = 5
            while (i < address.length) {
                val end = address.indexOf(',', i).let { if (it < 0) address.length else it }
                val part = address.substring(i, end)
                if (part.startsWith("path=")) {
                    val raw = part.substring(5)
                    val out = StringBuilder()
                    var j = 0
                    while (j < raw.length) {
                        if (raw[j] == '\\' && j + 1 < raw.length) { out.append(raw[j + 1]); j += 2 } else { out.append(raw[j]); j++ }
                    }
                    return out.toString()
                }
                i = end + 1
            }
            return null
        }

        fun currentUid(): Int {
            return try {
                java.io.File("/proc/self/status").readLines().firstOrNull { it.startsWith("Uid:") }
                    ?.split(Regex("\\s+"))?.getOrNull(1)?.toIntOrNull() ?: -1
            } catch (_: Exception) { -1 }
        }

        @Throws(IOException::class)
        fun connect(socketPath: String, uid: Int): SocketDBusConnection {
            val channel = SocketChannel.open(StandardProtocolFamily.UNIX)
            channel.connect(UnixDomainSocketAddress.of(Paths.get(socketPath)))
            // A Unix-domain channel has no Socket adapter (channel.socket() throws), so the byte
            // flow goes through NIO buffers directly.
            val auth = "AUTH EXTERNAL " + uid.toString().toByteArray(Charsets.US_ASCII)
                .joinToString("") { "%02x".format(it.toInt() and 0xFF) } + "\r\n"
            writeAll(channel, auth.toByteArray(Charsets.US_ASCII))
            // The auth exchange is the only phase with a deadline: a bus that never answers must
            // not hold the caller. A Unix channel has no SO_TIMEOUT, so the read is bounded with
            // a selector.
            readAuthReply(channel)
            writeAll(channel, "BEGIN\r\n".toByteArray(Charsets.US_ASCII))
            // The reader thread must then block indefinitely — a fingerprint wait sits idle far
            // longer than any timeout, and a timeout there would tear the connection down
            // mid-verify. close() ends the read.
            val connection = SocketDBusConnection(channel, ChannelInputStream(channel),
                ChannelOutputStream(channel))
            connection.readerThread.start()
            try {
                connection.call("org.freedesktop.DBus", "/org/freedesktop/DBus",
                    "org.freedesktop.DBus", "Hello", "", emptyList(), 5_000)
            } catch (error: Exception) {
                connection.close()
                throw IOException(error)
            }
            return connection
        }

        private fun writeAll(channel: SocketChannel, bytes: ByteArray) {
            val buffer = ByteBuffer.wrap(bytes)
            while (buffer.hasRemaining()) channel.write(buffer)
        }

        private fun readAuthReply(channel: SocketChannel) {
            channel.configureBlocking(false)
            val selector = Selector.open()
            try {
                channel.register(selector, SelectionKey.OP_READ)
                val deadline = System.nanoTime() + AUTH_TIMEOUT_MS * 1_000_000L
                val reply = StringBuilder()
                var done = false
                val buffer = ByteBuffer.allocate(256)
                while (!done) {
                    val remaining = deadline - System.nanoTime()
                    if (remaining <= 0) throw IOException("bus auth timed out")
                    // Once the selector reports readable, drain every byte already buffered: a
                    // one-byte read would leave the rest of the reply in the socket, and the
                    // selector will not report readable again for it.
                    if (selector.select(remaining / 1_000_000L) == 0) continue
                    while (!done) {
                        buffer.clear()
                        val count = channel.read(buffer)
                        if (count <= 0) break
                        for (i in 0 until count) {
                            val b = buffer.get(i).toInt() and 0xFF
                            if (b == '\n'.code) { done = true; break }
                            if (reply.length < 256) reply.append(b.toChar())
                        }
                    }
                }
                if (!reply.startsWith("OK")) throw IOException("bus refused auth")
            } finally {
                selector.close()
                channel.configureBlocking(true)
            }
        }
    }
}
