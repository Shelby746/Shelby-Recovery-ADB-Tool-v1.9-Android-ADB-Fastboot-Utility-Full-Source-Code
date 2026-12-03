package com.shelby.adb.tool.core

import android.hardware.usb.UsbDevice

/** Interface-level classification for a connected USB device. */
enum class UsbDeviceType(val label: String) {
    UNKNOWN("unknown"),
    ADB("adb"),
    FASTBOOT("fastboot"),
    FASTBOOTD("fastbootd"),
    MEDIATEK_PRELOADER("mediatek_preloader"),
    MEDIATEK_BROM("mediatek_brom"),
    MEDIATEK_DA("mediatek_da")
}

enum class UsbDeviceState(val label: String) {
    DISCONNECTED("disconnected"),
    CONNECTING("connecting"),
    CONNECTED("connected"),
    AUTHORIZED("authorized"),
    UNAUTHORIZED("unauthorized"),
    BUSY("busy"),
    ERROR("error")
}

/**
 * One detected USB target. Wraps the platform [UsbDevice] but stays a plain data holder so the
 * UI layer never has to touch hardware types.
 */
data class UsbDeviceInfo(
    val key: String,
    val serial: String,
    val vendorId: Int,
    val productId: Int,
    val deviceType: UsbDeviceType,
    val state: UsbDeviceState,
    val product: String?,
    val manufacturer: String?,
    val interfaceCount: Int,
    val lastSeen: String,
    val deviceName: String
) {
    val vidPid: String get() = String.format("0x%04X:0x%04X", vendorId, productId)

    val vendorLabel: String
        get() = Config.VENDOR_NAMES[vendorId] ?: manufacturer?.takeIf { it.isNotBlank() } ?: "Unknown"

    val canTalkAdb: Boolean
        get() = deviceType == UsbDeviceType.ADB

    val canTalkFastboot: Boolean
        get() = deviceType == UsbDeviceType.FASTBOOT || deviceType == UsbDeviceType.FASTBOOTD
}

/** Result of a permission request round trip. */
sealed class UsbPermissionResult {
    data class Granted(val device: UsbDevice) : UsbPermissionResult()
    data class Denied(val device: UsbDevice) : UsbPermissionResult()
    data object Detached : UsbPermissionResult()
}
