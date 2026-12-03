package com.shelby.adb.tool.core

import android.hardware.usb.UsbDevice
import java.io.File

/**
 * Fastboot operations backend: getvar, slot switching, flash, erase, reboot.
 */
class FastbootBackend(
    private val detector: UsbDetector,
    private val terminal: TerminalPanel
) {

    private var connection: FastbootConnection? = null
    private var active: UsbDeviceInfo? = null

    /** True once the target answered `getvar:is-userspace` with `yes` - i.e. fastbootd. */
    private var userspace = false

    /** True when the target carries a super partition, so `system` and friends are logical. */
    private var dynamicPartitions = false

    fun isConnected(): Boolean = connection != null

    fun activeDevice(): UsbDeviceInfo? = active

    /**
     * Fastbootd is the only place logical partitions can be written. The bootloader cannot
     * resize or map a logical partition, so a GSI write there fails with "not enough space"
     * or "unknown partition" on every target built after Android 10.
     */
    fun inFastbootd(): Boolean = userspace

    /** Target has a super partition, so its system-side partitions are logical. */
    fun isDynamic(): Boolean = dynamicPartitions

    /** Ask the target whether a single partition lives inside super. */
    fun isLogicalPartition(partition: String): Boolean =
        connection?.getVar("is-logical:$partition")?.trim()?.equals("yes", true) == true

    fun attach(info: UsbDeviceInfo, device: UsbDevice): Boolean {
        detach()
        val iface = UsbTransportFactory.fastbootInterface(device)
        if (iface == null) {
            terminal.error("No fastboot interface on ${info.deviceName}", device = info.serial, mode = "fastboot")
            return false
        }
        val usbConnection = detector.openConnection(device)
        if (usbConnection == null) {
            terminal.error("Could not open USB handle", device = info.serial, mode = "fastboot")
            return false
        }
        val transport = UsbTransportFactory.forInterface(usbConnection, iface)
        if (transport == null) {
            terminal.error("No bulk endpoints on fastboot interface", device = info.serial, mode = "fastboot")
            usbConnection.close()
            return false
        }

        val candidate = FastbootConnection(transport, terminal, info.serial)
        if (!candidate.connect()) {
            candidate.disconnect()
            return false
        }

        // Prove the link with a cheap getvar before declaring success.
        val probe = candidate.getVar("product")
        connection = candidate
        active = info
        userspace = candidate.getVar("is-userspace")?.trim()?.equals("yes", true) == true
        dynamicPartitions = candidate.getVar("super-partition-name") != null
        terminal.success(
            "Fastboot connected${if (probe != null) " ($probe)" else ""}" +
                if (userspace) " in fastbootd" else "",
            device = info.serial,
            mode = "fastboot"
        )
        return true
    }

    fun detach() {
        connection?.disconnect()
        connection = null
        active = null
        userspace = false
        dynamicPartitions = false
    }

    fun getVar(name: String): String? = connection?.getVar(name)

    fun getDeviceInfo(): Map<String, String> {
        val conn = connection ?: return emptyMap()
        val keys = listOf(
            "product", "variant", "version-bootloader", "version-baseband", "serialno",
            "secure", "current-slot", "slot-count", "slot-successful:a", "slot-successful:b",
            "max-download-size", "partition-type:boot", "battery-voltage", "unlocked"
        )
        val info = LinkedHashMap<String, String>()
        keys.forEach { key ->
            conn.getVar(key)?.let { value ->
                if (value.isNotBlank()) info[key] = value
            }
        }
        return info
    }

    fun setActiveSlot(slot: String): Boolean {
        val conn = connection ?: return false
        val ok = conn.setActiveSlot(slot)
        if (ok) {
            terminal.success("Active slot set to ${slot.uppercase()}", device = active?.serial, mode = "fastboot")
        } else {
            terminal.error("set_active ${slot.uppercase()} failed", device = active?.serial, mode = "fastboot")
        }
        return ok
    }

    fun flash(partition: String, file: File, onProgress: (Long, Long) -> Unit): Boolean {
        val conn = connection ?: return false
        if (!file.exists()) {
            terminal.error("Image missing: ${file.absolutePath}", device = active?.serial, mode = "fastboot")
            return false
        }
        return conn.flash(partition, file, onProgress)
    }

    fun erase(partition: String): Boolean {
        val conn = connection ?: return false
        return conn.erase(partition)
    }

    fun reboot(mode: String): Boolean {
        val conn = connection ?: return false
        val ok = conn.reboot(mode)
        if (ok) {
            terminal.success("Reboot to $mode requested", device = active?.serial, mode = "fastboot")
            detach()
        } else {
            terminal.error("Reboot to $mode failed", device = active?.serial, mode = "fastboot")
        }
        return ok
    }
}
