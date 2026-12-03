package com.shelby.adb.tool.core

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface

/** Builds a byte pipe for a given interface, picking the bulk IN/OUT pair. */
object UsbTransportFactory {

    fun forInterface(
        connection: UsbDeviceConnection,
        iface: UsbInterface
    ): UsbTransport? {
        var endpointIn: UsbEndpoint? = null
        var endpointOut: UsbEndpoint? = null

        for (i in 0 until iface.endpointCount) {
            val endpoint = iface.getEndpoint(i)
            if (endpoint.type != UsbConstants.USB_ENDPOINT_XFER_BULK) continue
            if (endpoint.direction == UsbConstants.USB_DIR_IN) {
                if (endpointIn == null) endpointIn = endpoint
            } else {
                if (endpointOut == null) endpointOut = endpoint
            }
        }

        val input = endpointIn ?: return null
        val output = endpointOut ?: return null
        return UsbTransport(connection, iface, input, output)
    }

    fun adbInterface(device: UsbDevice): UsbInterface? =
        findInterface(device, Config.ADB_INTERFACE_PROTOCOL)

    fun fastbootInterface(device: UsbDevice): UsbInterface? =
        findInterface(device, Config.FASTBOOT_INTERFACE_PROTOCOL)

    private fun findInterface(device: UsbDevice, protocol: Int): UsbInterface? {
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC &&
                iface.interfaceSubclass == Config.ADB_INTERFACE_SUBCLASS &&
                iface.interfaceProtocol == protocol
            ) {
                return iface
            }
        }
        return null
    }
}
