package com.shelby.adb.tool.core

import java.io.ByteArrayOutputStream
import java.security.PrivateKey
import javax.crypto.Cipher

class AdbException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Minimal but complete ADB-over-USB implementation.
 *
 * The wire protocol is a 24-byte little-endian header followed by a payload:
 *
 *   u32 command | u32 arg0 | u32 arg1 | u32 data_length | u32 data_check | u32 magic
 *   magic == command xor 0xFFFFFFFF
 *
 * Everything else is stream multiplexing on top of that: OPEN allocates a local stream id, the
 * device answers OKAY with its own remote id, WRTE carries data, CLSE tears down.
 */
class AdbConnection(
    private val transport: UsbTransport,
    private val keys: AdbKeyManager,
    private val terminal: TerminalPanel,
    private val deviceLabel: String?
) {

    @Volatile private var connected = false
    @Volatile private var running = false
    @Volatile private var maxData = Config.ADB_DEFAULT_MAX_DATA

    private var readerThread: Thread? = null
    private var nextLocalId = 0
    private var authAttempts = 0

    private val streams = HashMap<Int, Stream>()
    private val streamsLock = Any()

    private class Stream(val localId: Int) {
        @Volatile var remoteId = 0
        @Volatile var opened = false
        @Volatile var closed = false
        @Volatile var pendingAcks = 0
        val buffer = ByteArrayOutputStream()
        val monitor = Object()
    }

    // ---------------------------------------------------------------- connection

    fun connect(timeoutMs: Int = 20_000): Boolean {
        if (!transport.claim()) {
            terminal.error("Could not claim ADB interface", device = deviceLabel, mode = "adb")
            return false
        }

        val identity = "host::${Config.ADB_HOST_FEATURES}\u0000".toByteArray(Charsets.UTF_8)
        if (!sendPacket(Config.A_CNXN, Config.A_VERSION_SKIP_CHECKSUM, Config.ADB_MAX_DATA, identity)) {
            terminal.error("Failed to send CNXN", device = deviceLabel, mode = "adb")
            return false
        }

        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val message = readPacket(3_000) ?: continue
            when (message.command) {
                Config.A_AUTH -> handleAuth(message)
                Config.A_CNXN -> {
                    maxData = if (message.arg1 in 512..(1024 * 1024)) message.arg1 else Config.ADB_DEFAULT_MAX_DATA
                    connected = true
                    startReader()
                    terminal.success(
                        "ADB handshake complete (maxdata=$maxData)",
                        device = deviceLabel,
                        mode = "adb"
                    )
                    return true
                }
                Config.A_STLS -> {
                    // We do not implement ADB over TLS. Declining with version 0 keeps the
                    // session in plaintext, which adbd still accepts.
                    sendPacket(Config.A_STLS, 0, 0, ByteArray(0))
                }
                else -> Unit
            }
        }

        terminal.error("ADB handshake timed out", device = deviceLabel, mode = "adb")
        return false
    }

    fun isConnected(): Boolean = connected

    fun disconnect() {
        running = false
        readerThread?.interrupt()
        readerThread = null
        connected = false
        synchronized(streamsLock) {
            streams.values.forEach { stream ->
                synchronized(stream.monitor) { stream.closed = true; stream.monitor.notifyAll() }
            }
            streams.clear()
        }
        transport.close()
    }

    // ---------------------------------------------------------------- authentication

    private fun handleAuth(message: AdbMessage) {
        when (message.arg0) {
            Config.AUTH_TOKEN -> {
                authAttempts++
                if (authAttempts == 1) {
                    val signature = signToken(message.payload)
                    if (signature != null) {
                        sendPacket(Config.A_AUTH, Config.AUTH_SIGNATURE, 0, signature)
                        terminal.info("Sent ADB auth signature", device = deviceLabel, mode = "adb")
                    }
                } else {
                    val publicKey = (keys.publicKeyAdbString() + "\u0000").toByteArray(Charsets.UTF_8)
                    sendPacket(Config.A_AUTH, Config.AUTH_RSAPUBLICKEY, 0, publicKey)
                    terminal.warn(
                        "Sent ADB public key - accept the prompt on the device",
                        device = deviceLabel,
                        mode = "adb"
                    )
                }
            }
            else -> Unit
        }
    }

    /**
     * adb signs the raw 20-byte token, which is already a SHA-1 digest. That means PKCS#1 v1.5
     * over the SHA-1 DigestInfo prefix - not a fresh hash of the token.
     */
    private fun signToken(token: ByteArray): ByteArray? {
        if (token.size != 20) return null
        return runCatching {
            val digestInfo = byteArrayOf(
                0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2B, 0x0E, 0x03, 0x02, 0x1A,
                0x05, 0x00, 0x04, 0x14
            ) + token
            val privateKey: PrivateKey = keys.keyPair().private
            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.ENCRYPT_MODE, privateKey)
            cipher.doFinal(digestInfo)
        }.getOrNull()
    }

    // ---------------------------------------------------------------- packet io

    private fun sendPacket(command: Int, arg0: Int, arg1: Int, payload: ByteArray): Boolean {
        val header = ByteArray(24)
        putLe32(header, 0, command)
        putLe32(header, 4, arg0)
        putLe32(header, 8, arg1)
        putLe32(header, 12, payload.size)
        putLe32(header, 16, checksum(payload))
        putLe32(header, 20, command xor -1)
        val packet = if (payload.isEmpty()) header else header + payload
        return transport.write(packet)
    }

    private fun readPacket(timeoutMs: Int): AdbMessage? {
        val header = transport.readExact(24, timeoutMs) ?: return null
        val command = getLe32(header, 0)
        val arg0 = getLe32(header, 4)
        val arg1 = getLe32(header, 8)
        val length = getLe32(header, 12)
        val magic = getLe32(header, 20)

        if (magic != (command xor -1)) {
            terminal.error("ADB packet magic mismatch", device = deviceLabel, mode = "adb")
            return null
        }
        if (length < 0 || length > 1024 * 1024) {
            terminal.error("ADB packet length out of range: $length", device = deviceLabel, mode = "adb")
            return null
        }

        val payload = if (length == 0) ByteArray(0) else transport.readExact(length, timeoutMs) ?: return null
        return AdbMessage(command, arg0, arg1, payload)
    }

    /** Sum-of-bytes checksum. Named CRC in the spec, but it is a plain byte sum. */
    private fun checksum(data: ByteArray): Int {
        var sum = 0
        for (byte in data) sum += byte.toInt() and 0xFF
        return sum
    }

    // ---------------------------------------------------------------- reader

    private fun startReader() {
        running = true
        readerThread = Thread({
            while (running) {
                val message = readPacket(1_000) ?: continue
                dispatch(message)
            }
        }, "adb-reader").apply {
            isDaemon = true
            start()
        }
    }

    private fun dispatch(message: AdbMessage) {
        when (message.command) {
            Config.A_OKAY -> {
                val stream = streamByLocalId(message.arg1) ?: return
                synchronized(stream.monitor) {
                    if (!stream.opened) {
                        // First OKAY after OPEN carries the device's stream id.
                        stream.remoteId = message.arg0
                        stream.opened = true
                    } else if (stream.pendingAcks > 0) {
                        // Every later OKAY retires one in-flight WRTE.
                        stream.pendingAcks--
                    }
                    stream.monitor.notifyAll()
                }
            }

            Config.A_WRTE -> {
                val stream = streamByLocalId(message.arg1) ?: return
                synchronized(stream.monitor) {
                    stream.buffer.write(message.payload)
                    stream.monitor.notifyAll()
                }
                sendPacket(Config.A_OKAY, stream.localId, stream.remoteId, ByteArray(0))
            }

            Config.A_CLSE -> {
                val stream = streamByLocalId(message.arg1) ?: return
                synchronized(stream.monitor) {
                    stream.closed = true
                    stream.monitor.notifyAll()
                }
                sendPacket(Config.A_CLSE, stream.localId, stream.remoteId, ByteArray(0))
            }

            Config.A_AUTH -> handleAuth(message)
            else -> Unit
        }
    }

    private fun streamByLocalId(localId: Int): Stream? = synchronized(streamsLock) { streams[localId] }

    // ---------------------------------------------------------------- streams

    private fun openService(name: String, timeoutMs: Int = 10_000): Stream? {
        val localId = synchronized(streamsLock) { ++nextLocalId }
        val stream = Stream(localId)
        synchronized(streamsLock) { streams[localId] = stream }

        val payload = (name + "\u0000").toByteArray(Charsets.UTF_8)
        if (!sendPacket(Config.A_OPEN, localId, 0, payload)) {
            synchronized(streamsLock) { streams.remove(localId) }
            return null
        }

        val deadline = System.currentTimeMillis() + timeoutMs
        synchronized(stream.monitor) {
            while (!stream.opened && !stream.closed && running) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0) break
                stream.monitor.wait(remaining)
            }
        }

        if (!stream.opened) {
            closeStream(stream)
            return null
        }
        return stream
    }

    private fun writeToStream(stream: Stream, data: ByteArray) {
        val chunkSize = minOf(maxData, 64 * 1024)
        var offset = 0
        while (offset < data.size) {
            val chunk = minOf(data.size - offset, chunkSize)
            val slice = data.copyOfRange(offset, offset + chunk)

            // Keep at most WRITE_WINDOW unacknowledged packets in flight so we never overrun
            // the device's receive buffer.
            synchronized(stream.monitor) {
                var waited = 0L
                while (stream.pendingAcks >= WRITE_WINDOW && waited < 30_000) {
                    stream.monitor.wait(200)
                    waited += 200
                }
                stream.pendingAcks++
            }

            if (!sendPacket(Config.A_WRTE, stream.localId, stream.remoteId, slice)) return
            offset += chunk
        }
    }

    private fun closeStream(stream: Stream) {
        runCatching { sendPacket(Config.A_CLSE, stream.localId, stream.remoteId, ByteArray(0)) }
        synchronized(streamsLock) { streams.remove(stream.localId) }
    }

    /** Pull whatever the stream has buffered, waiting up to [timeoutMs] for something to arrive. */
    private fun readFromStream(stream: Stream, timeoutMs: Int = 5_000): ByteArray? {
        val deadline = System.currentTimeMillis() + timeoutMs
        synchronized(stream.monitor) {
            while (stream.buffer.size() == 0 && !stream.closed) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0) break
                stream.monitor.wait(remaining)
            }
            if (stream.buffer.size() == 0) return null
            val bytes = stream.buffer.toByteArray()
            stream.buffer.reset()
            return bytes
        }
    }

    // ---------------------------------------------------------------- shell

    /** Run a shell command and collect stdout+stderr until the stream closes. */
    fun shell(command: String, timeoutMs: Int = 20_000): String {
        if (!connected) throw AdbException("ADB not connected")
        val stream = openService("shell:$command") ?: throw AdbException("Could not open shell stream")
        val out = ByteArrayOutputStream()
        val deadline = System.currentTimeMillis() + timeoutMs

        try {
            while (System.currentTimeMillis() < deadline) {
                val chunk = readFromStream(stream, 1_000)
                if (chunk != null) out.write(chunk)
                if (stream.closed && stream.buffer.size() == 0) break
            }
        } finally {
            closeStream(stream)
        }
        return out.toString("UTF-8")
    }

    /** Fire a named adb service (used by reboot) that produces no meaningful output. */
    fun service(name: String, timeoutMs: Int = 5_000): Boolean {
        if (!connected) throw AdbException("ADB not connected")
        val stream = openService(name, timeoutMs) ?: return false
        // Drain briefly so the device does not choke on an unread stream, then release.
        runCatching { readFromStream(stream, 500) }
        closeStream(stream)
        return true
    }

    // ---------------------------------------------------------------- sync (push/pull)

    /**
     * The sync protocol: 8-byte id + 4-byte length, then payload.
     *   SEND <len> <path> <mode>  DATA <len> <bytes>  DONE <mtime>
     *   RECV <len> <path>         DATA <len> <bytes>  DONE <0>
     */
    fun pushFile(remotePath: String, data: ByteArray, mode: Int = 0x1A4): Boolean {
        if (!connected) throw AdbException("ADB not connected")
        val stream = openService("sync:") ?: throw AdbException("Could not open sync stream")
        try {
            val send = ByteArrayOutputStream()
            send.write("SEND".toByteArray(Charsets.US_ASCII))
            send.write(le32(remotePath.length))
            send.write(remotePath.toByteArray(Charsets.UTF_8))
            send.write(le32(mode))
            writeToStream(stream, send.toByteArray())

            var offset = 0
            val chunkSize = minOf(maxData - 8, 64 * 1024)
            while (offset < data.size) {
                val chunk = minOf(data.size - offset, chunkSize)
                val packet = ByteArrayOutputStream()
                packet.write("DATA".toByteArray(Charsets.US_ASCII))
                packet.write(le32(chunk))
                packet.write(data, offset, chunk)
                writeToStream(stream, packet.toByteArray())
                offset += chunk
            }

            val done = ByteArrayOutputStream()
            done.write("DONE".toByteArray(Charsets.US_ASCII))
            // sync DONE carries a 32-bit mtime; the device ignores it for SEND anyway.
            done.write(le32((System.currentTimeMillis() / 1000L).toInt()))
            writeToStream(stream, done.toByteArray())

            val response = readFromStream(stream, 10_000) ?: return false
            return parseSyncStatus(response) == "OKAY"
        } finally {
            closeStream(stream)
        }
    }

    fun pullFile(remotePath: String): ByteArray? {
        if (!connected) throw AdbException("ADB not connected")
        val stream = openService("sync:") ?: throw AdbException("Could not open sync stream")
        val out = ByteArrayOutputStream()
        try {
            val recv = ByteArrayOutputStream()
            recv.write("RECV".toByteArray(Charsets.US_ASCII))
            recv.write(le32(remotePath.length))
            recv.write(remotePath.toByteArray(Charsets.UTF_8))
            writeToStream(stream, recv.toByteArray())

            while (true) {
                val chunk = readFromStream(stream, 10_000)
                if (chunk == null) break
                var cursor = 0
                while (cursor + 8 <= chunk.size) {
                    val id = String(chunk, cursor, 4, Charsets.US_ASCII)
                    val length = getLe32(chunk, cursor + 4)
                    if (id == "FAIL") return null
                    if (id == "DONE") return out.toByteArray()
                    if (cursor + 8 + length > chunk.size) break
                    out.write(chunk, cursor + 8, length)
                    cursor += 8 + length
                }
                if (stream.closed) break
            }
            return out.toByteArray()
        } finally {
            closeStream(stream)
        }
    }

    private fun parseSyncStatus(response: ByteArray): String? {
        if (response.size < 4) return null
        return String(response, 0, 4, Charsets.US_ASCII)
    }

    // ---------------------------------------------------------------- helpers

    private fun le32(value: Int): ByteArray = ByteArray(4).also { putLe32(it, 0, value) }

    private fun putLe32(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xFF).toByte()
        target[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        target[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        target[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun getLe32(source: ByteArray, offset: Int): Int =
        (source[offset].toInt() and 0xFF) or
            ((source[offset + 1].toInt() and 0xFF) shl 8) or
            ((source[offset + 2].toInt() and 0xFF) shl 16) or
            ((source[offset + 3].toInt() and 0xFF) shl 24)

    private companion object {
        const val WRITE_WINDOW = 4
    }
}

data class AdbMessage(
    val command: Int,
    val arg0: Int,
    val arg1: Int,
    val payload: ByteArray
)
