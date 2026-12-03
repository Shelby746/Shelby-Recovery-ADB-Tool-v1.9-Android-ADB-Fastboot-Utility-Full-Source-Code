package com.shelby.adb.tool.core

import java.io.File
import java.io.FileInputStream

class FastbootException(message: String, cause: Throwable? = null) : Exception(message, cause)

sealed class FastbootResponse {
    data class Okay(val value: String) : FastbootResponse()
    data class Data(val length: Int) : FastbootResponse()
    data class Info(val message: String) : FastbootResponse()
    data class Fail(val reason: String) : FastbootResponse()
}

/**
 * Fastboot protocol over USB bulk endpoints.
 *
 * Commands are NUL-terminated ASCII, max 64 bytes. Replies are one 64-byte packet starting with
 * OKAY / FAIL / DATA / INFO. INFO replies are informational and are followed by the real answer,
 * so the reader loops until it hits a terminal status.
 */
class FastbootConnection(
    private val transport: UsbTransport,
    private val terminal: TerminalPanel,
    private val deviceLabel: String?
) {

    private val buffer = ByteArray(64)
    private var claimed = false

    fun connect(): Boolean {
        claimed = transport.claim()
        if (!claimed) {
            terminal.error("Could not claim fastboot interface", device = deviceLabel, mode = "fastboot")
        }
        return claimed
    }

    fun disconnect() {
        if (claimed) transport.release()
        transport.close()
        claimed = false
    }

    fun command(raw: String, timeoutMs: Int = 10_000): FastbootResponse {
        if (!send(raw)) return FastbootResponse.Fail("transport write failed")
        return awaitResponse(timeoutMs)
    }

    private fun send(raw: String): Boolean {
        val bytes = raw.toByteArray(Charsets.US_ASCII)
        if (bytes.size > 64) return false
        val framed = bytes + 0.toByte()
        return transport.write(framed, 5_000)
    }

    private fun awaitResponse(timeoutMs: Int): FastbootResponse {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val read = transport.read(64, 5_000) ?: continue
            val text = String(read, Charsets.US_ASCII).trimEnd('\u0000', '\n', '\r')
            if (text.length < 4) continue
            val tag = text.substring(0, 4)
            val payload = text.substring(4)
            when (tag) {
                "OKAY" -> return FastbootResponse.Okay(payload)
                "FAIL" -> return FastbootResponse.Fail(payload)
                "DATA" -> return FastbootResponse.Data(payload.trim().toIntOrNull(16) ?: 0)
                "INFO" -> {
                    terminal.info(payload, device = deviceLabel, mode = "fastboot")
                    continue
                }
                else -> continue
            }
        }
        return FastbootResponse.Fail("no response from device")
    }

    /** Download a payload and wait for the device to accept it. */
    private fun download(
        file: File,
        onProgress: (transferred: Long, total: Long) -> Unit
    ): Boolean {
        val size = file.length()
        val header = command(String.format("download:%08x", size), 10_000)
        if (header !is FastbootResponse.Data) {
            val reason = (header as? FastbootResponse.Fail)?.reason ?: "unexpected reply to download"
            terminal.error(reason, device = deviceLabel, mode = "fastboot")
            return false
        }

        val expected = header.length
        var sent = 0L
        val chunk = ByteArray(64 * 1024)
        FileInputStream(file).use { input ->
            while (sent < expected) {
                val read = input.read(chunk, 0, minOf(chunk.size.toLong(), expected - sent).toInt())
                if (read <= 0) break
                if (!transport.write(chunk.copyOf(read), 30_000)) {
                    terminal.error("USB write failed during download", device = deviceLabel, mode = "fastboot")
                    return false
                }
                sent += read
                onProgress(sent, expected.toLong())
            }
        }

        if (sent != expected.toLong()) {
            terminal.error("Short download: $sent of $expected bytes", device = deviceLabel, mode = "fastboot")
            return false
        }

        return when (val result = awaitResponse(120_000)) {
            is FastbootResponse.Okay -> true
            is FastbootResponse.Fail -> {
                terminal.error(result.reason, device = deviceLabel, mode = "fastboot")
                false
            }
            else -> false
        }
    }

    fun flash(partition: String, file: File, onProgress: (Long, Long) -> Unit): Boolean {
        terminal.info(
            "Flashing $partition <- ${file.name} (${file.length()} bytes)",
            device = deviceLabel,
            mode = "fastboot"
        )
        when (val response = command("flash:$partition", 15_000)) {
            is FastbootResponse.Okay -> return true
            is FastbootResponse.Data -> {
                if (!download(file, onProgress)) return false
                return when (val final = awaitResponse(120_000)) {
                    is FastbootResponse.Okay -> true
                    is FastbootResponse.Fail -> {
                        terminal.error(final.reason, device = deviceLabel, mode = "fastboot")
                        false
                    }
                    else -> false
                }
            }
            is FastbootResponse.Fail -> {
                terminal.error(response.reason, device = deviceLabel, mode = "fastboot")
                return false
            }
            else -> return false
        }
    }

    fun erase(partition: String): Boolean = when (val response = command("erase:$partition", 60_000)) {
        is FastbootResponse.Okay -> true
        is FastbootResponse.Fail -> {
            terminal.error(response.reason, device = deviceLabel, mode = "fastboot")
            false
        }
        else -> false
    }

    fun getVar(name: String): String? = when (val response = command("getvar:$name", 10_000)) {
        is FastbootResponse.Okay -> response.value
        else -> null
    }

    fun reboot(mode: String = "system"): Boolean {
        val commandName = when (mode) {
            "bootloader" -> "reboot-bootloader"
            "recovery" -> "reboot-recovery"
            "fastbootd" -> "reboot-fastboot"
            else -> "reboot"
        }
        return command(commandName, 10_000) is FastbootResponse.Okay
    }

    fun setActiveSlot(slot: String): Boolean {
        val normalized = slot.trim().lowercase()
        if (normalized != "a" && normalized != "b") return false
        return command("set_active:$normalized", 10_000) is FastbootResponse.Okay
    }
}
