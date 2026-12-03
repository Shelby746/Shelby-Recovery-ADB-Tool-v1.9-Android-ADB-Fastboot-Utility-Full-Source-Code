package com.shelby.adb.tool.core

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Single source of truth for USB device discovery on Android.
 *
 * The Python build shelled out to `adb devices` / `fastboot devices`. There is no such luxury
 * inside an APK, so classification is done from the USB descriptors directly.
 */
class UsbDetector(
    private val context: Context,
    private val terminal: TerminalPanel
) {

    private val manager: UsbManager =
        context.getSystemService(Context.USB_SERVICE) as UsbManager

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val known = ConcurrentHashMap<String, UsbDeviceInfo>()

    private var permissionCallback: ((UsbPermissionResult) -> Unit)? = null
    private var receiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val device = resolveDevice(intent)
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    val cb = permissionCallback
                    permissionCallback = null
                    if (device == null) {
                        cb?.invoke(UsbPermissionResult.Detached)
                    } else if (granted) {
                        terminal.success("USB permission granted for ${device.deviceName}", mode = "usb")
                        cb?.invoke(UsbPermissionResult.Granted(device))
                    } else {
                        terminal.error("USB permission denied for ${device.deviceName}", mode = "usb")
                        cb?.invoke(UsbPermissionResult.Denied(device))
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE) as? UsbDevice
                    if (device != null) {
                        terminal.success(
                            "Device attached: ${device.deviceName}",
                            device = device.deviceName,
                            mode = "usb"
                        )
                    }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device = intent.getParcelableExtra(UsbManager.EXTRA_DEVICE) as? UsbDevice
                    if (device != null) {
                        terminal.warn(
                            "Device detached: ${device.deviceName}",
                            device = device.deviceName,
                            mode = "usb"
                        )
                    }
                }
            }
        }
    }

    fun start() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // USB permission + attach broadcasts come from the system, so the receiver has to be
            // exported. The custom permission intent is package-scoped, so nothing else can reach it.
            context.registerReceiver(usbReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(usbReceiver, filter)
        }
        receiverRegistered = true
    }

    fun stop() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(usbReceiver) }
        receiverRegistered = false
    }

    /** Re-scan the bus. Returns the current device list and logs arrivals/removals. */
    fun refresh(): List<UsbDeviceInfo> {
        val now = timeFormat.format(Date())
        val devices = manager.deviceList.values.map { buildInfo(it, now) }
        val currentKeys = devices.map { it.key }.toSet()

        devices.forEach { info ->
            val previous = known[info.key]
            if (previous == null) {
                terminal.info(
                    "Device arrived: ${info.vidPid} (${info.deviceType.label})",
                    device = info.deviceName,
                    mode = "usb"
                )
            }
            known[info.key] = info
        }

        known.keys.filter { it !in currentKeys }.forEach { stale ->
            val old = known.remove(stale)
            terminal.info("Device removed: ${old?.vidPid}", device = old?.deviceName, mode = "usb")
        }

        return devices.sortedWith(compareBy({ it.deviceType.ordinal }, { it.serial }))
    }

    fun hasPermission(device: UsbDevice): Boolean = manager.hasPermission(device)

    fun requestPermission(device: UsbDevice, callback: (UsbPermissionResult) -> Unit) {
        if (manager.hasPermission(device)) {
            callback(UsbPermissionResult.Granted(device))
            return
        }
        permissionCallback = callback
        // MUTABLE is required on API 31+ so the system can attach EXTRA_DEVICE and
        // EXTRA_PERMISSION_GRANTED; UPDATE_CURRENT keeps the intent unique per request.
        val flags = PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val intent = Intent(ACTION_USB_PERMISSION)
            .setPackage(context.packageName)
            .putExtra(EXTRA_DEVICE_KEY, platformKey(device))
        val pending = PendingIntent.getBroadcast(
            context,
            0,
            intent,
            flags
        )
        manager.requestPermission(device, pending)
        terminal.info("Requesting USB permission for ${device.deviceName}", mode = "usb")
    }

    /** Locate the live platform device behind a detected entry. */
    fun findPlatformDevice(key: String): UsbDevice? =
        manager.deviceList.values.firstOrNull { platformKey(it) == key }

    fun openConnection(device: UsbDevice): UsbDeviceConnection? =
        runCatching { manager.openDevice(device) }.getOrNull()

    fun findInterface(device: UsbDevice, subclass: Int, protocol: Int): UsbInterface? {
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC &&
                iface.interfaceSubclass == subclass &&
                iface.interfaceProtocol == protocol
            ) {
                return iface
            }
        }
        return null
    }

    private fun buildInfo(device: UsbDevice, now: String): UsbDeviceInfo {
        val type = classify(device)
        val state = when {
            manager.hasPermission(device) -> UsbDeviceState.AUTHORIZED
            else -> UsbDeviceState.CONNECTED
        }
        val serial = runCatching { device.serialNumber }.getOrNull()
            ?: String.format(Locale.US, "%04X:%04X", device.vendorId, device.productId)

        return UsbDeviceInfo(
            key = platformKey(device),
            serial = serial,
            vendorId = device.vendorId,
            productId = device.productId,
            deviceType = type,
            state = state,
            product = runCatching { device.productName }.getOrNull(),
            manufacturer = runCatching { device.manufacturerName }.getOrNull(),
            interfaceCount = device.interfaceCount,
            lastSeen = now,
            deviceName = device.deviceName
        )
    }

    private fun classify(device: UsbDevice): UsbDeviceType {
        // Interface descriptors are authoritative - a device can expose several personalities.
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass != UsbConstants.USB_CLASS_VENDOR_SPEC) continue
            if (iface.interfaceSubclass == Config.ADB_INTERFACE_SUBCLASS) {
                when (iface.interfaceProtocol) {
                    Config.ADB_INTERFACE_PROTOCOL -> return UsbDeviceType.ADB
                    Config.FASTBOOT_INTERFACE_PROTOCOL -> return UsbDeviceType.FASTBOOT
                }
            }
        }

        // Fall back to VID/PID knowledge for preloader-class devices that expose no ADB iface.
        val vidPid = device.vendorId to device.productId
        Config.MEDIATEK_HINTS[vidPid]?.let { return it }

        val name = buildString {
            append(runCatching { device.productName }.getOrNull() ?: "")
            append(' ')
            append(runCatching { device.manufacturerName }.getOrNull() ?: "")
        }.lowercase()

        if (name.contains("fastboot")) return UsbDeviceType.FASTBOOT
        if (name.contains("preloader")) return UsbDeviceType.MEDIATEK_PRELOADER
        if (name.contains("adb")) return UsbDeviceType.ADB

        Config.ADB_HINTS[vidPid]?.let { return it }
        Config.FASTBOOT_HINTS[vidPid]?.let { return it }

        return UsbDeviceType.UNKNOWN
    }

    private fun platformKey(device: UsbDevice): String =
        "${device.deviceId}:${device.vendorId}:${device.productId}"

    private fun resolveDevice(intent: Intent): UsbDevice? {
        // Go through the bundle: the typed getParcelableExtra overload needs an explicit type
        // argument on API 33+ and is deprecated either way.
        @Suppress("DEPRECATION")
        (intent.extras?.get(UsbManager.EXTRA_DEVICE) as? UsbDevice)?.let { return it }
        val key = intent.getStringExtra(EXTRA_DEVICE_KEY) ?: return null
        return findPlatformDevice(key)
    }

    companion object {
        const val ACTION_USB_PERMISSION = "com.shelby.adb.tool.USB_PERMISSION"
        const val EXTRA_DEVICE_KEY = "com.shelby.adb.tool.EXTRA_DEVICE_KEY"
    }
}
