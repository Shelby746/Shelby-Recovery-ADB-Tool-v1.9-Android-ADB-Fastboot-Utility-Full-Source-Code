package com.shelby.adb.tool.core

import android.hardware.usb.UsbDevice
import java.io.File

/**
 * ADB operations backend. One live connection at a time, same as the Python build.
 */
class AdbBackend(
    private val detector: UsbDetector,
    private val keys: AdbKeyManager,
    private val terminal: TerminalPanel
) {

    private var connection: AdbConnection? = null
    private var active: UsbDeviceInfo? = null

    fun isConnected(): Boolean = connection?.isConnected() == true

    fun activeDevice(): UsbDeviceInfo? = active

    fun attach(info: UsbDeviceInfo, device: UsbDevice): Boolean {
        detach()
        val platform = device
        val iface = UsbTransportFactory.adbInterface(platform)
        if (iface == null) {
            terminal.error("No ADB interface on ${info.deviceName}", device = info.serial, mode = "adb")
            return false
        }
        val usbConnection = detector.openConnection(platform)
        if (usbConnection == null) {
            terminal.error("Could not open USB handle", device = info.serial, mode = "adb")
            return false
        }
        val transport = UsbTransportFactory.forInterface(usbConnection, iface)
        if (transport == null) {
            terminal.error("No bulk endpoints on ADB interface", device = info.serial, mode = "adb")
            usbConnection.close()
            return false
        }

        val candidate = AdbConnection(transport, keys, terminal, info.serial)
        if (!candidate.connect()) {
            candidate.disconnect()
            return false
        }
        connection = candidate
        active = info
        return true
    }

    fun detach() {
        connection?.disconnect()
        connection = null
        active = null
    }

    fun getState(): String? {
        val conn = connection ?: return null
        return runCatching {
            conn.shell("getprop ro.boot.verifiedbootstate >/dev/null 2>&1; getprop ro.serialno")
                .trim()
                .ifBlank { "device" }
        }.getOrNull()
    }

    fun getProperties(): Map<String, String> {
        val conn = connection ?: return emptyMap()
        val raw = runCatching { conn.shell("getprop") }.getOrElse {
            terminal.error("getprop failed: ${it.message}", device = active?.serial, mode = "adb")
            return emptyMap()
        }
        val props = LinkedHashMap<String, String>()
        raw.lineSequence().forEach { line ->
            val open = line.indexOf(": [")
            if (open < 0) return@forEach
            val key = line.substring(0, open).trim()
            val value = line.substring(open + 3).removeSuffix("]")
            props[key] = value
        }
        return props
    }

    fun reboot(mode: String): Boolean {
        val conn = connection ?: return false
        val service = when (mode) {
            "system" -> "reboot:"
            "recovery" -> "reboot:recovery"
            "bootloader" -> "reboot:bootloader"
            "sideload" -> "reboot:sideload"
            "fastbootd" -> "reboot:fastboot"
            else -> return false
        }
        val ok = runCatching { conn.service(service) }.getOrDefault(false)
        if (ok) {
            terminal.success("Reboot to $mode requested", device = active?.serial, mode = "adb")
            detach()
        } else {
            terminal.error("Reboot to $mode failed", device = active?.serial, mode = "adb")
        }
        return ok
    }

    fun push(local: File, remote: String): Boolean {
        val conn = connection ?: return false
        if (!local.exists()) {
            terminal.error("Local file missing: ${local.absolutePath}", device = active?.serial, mode = "adb")
            return false
        }
        return runCatching {
            conn.pushFile(remote, local.readBytes())
            terminal.success("Pushed ${local.name} -> $remote", device = active?.serial, mode = "adb")
            true
        }.getOrElse {
            terminal.error("Push failed: ${it.message}", device = active?.serial, mode = "adb")
            false
        }
    }

    fun pull(remote: String, destination: File): Boolean {
        val conn = connection ?: return false
        return runCatching {
            val bytes = conn.pullFile(remote) ?: run {
                terminal.error("Pull returned nothing for $remote", device = active?.serial, mode = "adb")
                return false
            }
            destination.parentFile?.mkdirs()
            destination.writeBytes(bytes)
            terminal.success("Pulled $remote -> ${destination.name} (${bytes.size} bytes)", device = active?.serial, mode = "adb")
            true
        }.getOrElse {
            terminal.error("Pull failed: ${it.message}", device = active?.serial, mode = "adb")
            false
        }
    }

    fun shell(command: String): String {
        val conn = connection ?: return ""
        return runCatching { conn.shell(command) }.getOrElse {
            terminal.error("Shell failed: ${it.message}", device = active?.serial, mode = "adb")
            ""
        }
    }
}
