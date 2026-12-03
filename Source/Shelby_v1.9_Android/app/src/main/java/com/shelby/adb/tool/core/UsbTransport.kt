package com.shelby.adb.tool.core

import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface

/**
 * Thin, dumb byte pipe over a claimed USB interface.
 *
 * Both the ADB and fastboot protocols ride on this - the only difference is which interface
 * subclass/protocol they live on.
 */
class UsbTransport(
    private val connection: UsbDeviceConnection,
    private val iface: UsbInterface,
    val endpointIn: UsbEndpoint,
    val endpointOut: UsbEndpoint
) {

    private var claimed = false

    fun claim(): Boolean {
        if (claimed) return true
        claimed = runCatching { connection.claimInterface(iface, true) }.getOrDefault(false)
        return claimed
    }

    fun release() {
        if (!claimed) return
        runCatching { connection.releaseInterface(iface) }
        claimed = false
    }

    fun close() {
        release()
        runCatching { connection.close() }
    }

    /** Bulk write, retrying on partial transfers. Returns false on hard failure. */
    fun write(data: ByteArray, timeoutMs: Int = 5000): Boolean {
        var offset = 0
        while (offset < data.size) {
            val chunk = minOf(data.size - offset, 16384)
            val slice = ByteArray(chunk)
            System.arraycopy(data, offset, slice, 0, chunk)
            val sent = connection.bulkTransfer(endpointOut, slice, chunk, timeoutMs)
            if (sent <= 0) return false
            offset += sent
        }
        return true
    }

    /**
     * Read up to [len] bytes. Returns null on timeout or error.
     *
     * Note: Android bulkTransfer returns -1 for both timeout and error, so callers that need to
     * distinguish should keep their own deadline.
     */
    fun read(len: Int, timeoutMs: Int = 5000): ByteArray? {
        val buffer = ByteArray(len)
        val read = connection.bulkTransfer(endpointIn, buffer, len, timeoutMs)
        if (read <= 0) return null
        return if (read == len) buffer else buffer.copyOf(read)
    }

    /** Read exactly [len] bytes or fail. */
    fun readExact(len: Int, timeoutMs: Int = 5000): ByteArray? {
        val out = ByteArray(len)
        var offset = 0
        var remainingTimeout = timeoutMs
        while (offset < len) {
            val chunk = ByteArray(len - offset)
            val read = connection.bulkTransfer(endpointIn, chunk, len - offset, remainingTimeout)
            if (read <= 0) return null
            System.arraycopy(chunk, 0, out, offset, read)
            offset += read
            if (remainingTimeout > 0) remainingTimeout = maxOf(200, remainingTimeout - 100)
        }
        return out
    }

    fun controlTransfer(requestType: Int, request: Int, value: Int, index: Int, buffer: ByteArray, length: Int): Int =
        connection.controlTransfer(requestType, request, value, index, buffer, length, 1000)
}
