package com.shelby.adb.tool.core

import com.shelby.adb.tool.ui.ImageSlot
import java.io.File

/**
 * What an image file claims to be, read from its leading magic bytes.
 *
 * This is a sniff, not a validation: it tells you whether the file you picked is a boot
 * image, a vbmeta image, a sparse image or a filesystem image. It cannot tell you whether
 * the image matches the firmware on the target - nothing on the phone can.
 */
enum class ImageFormat(val label: String) {
    BOOT("android boot"),
    VBMETA("avb vbmeta"),
    SPARSE("android sparse"),
    EXT4("ext4"),
    EROFS("erofs"),
    RAW("raw"),
    UNKNOWN("unrecognised")
}

object ImageInspector {

    private val BOOT_MAGIC = byteArrayOf(
        0x41, 0x4E, 0x44, 0x52, 0x4F, 0x49, 0x44, 0x21 // "ANDROID!"
    )
    private val VBMETA_MAGIC = byteArrayOf(0x41, 0x56, 0x42, 0x30) // "AVB0"
    private val SPARSE_MAGIC = byteArrayOf(0x3A.toByte(), 0xFF.toByte(), 0x26, 0xED.toByte())

    /** Read enough of the file to cover the ext4 superblock magic at 0x438 and erofs at 0x400. */
    private const val PROBE = 4096

    fun sniff(file: File): ImageFormat {
        val head = ByteArray(PROBE)
        val read = runCatching { file.inputStream().use { it.read(head) } }.getOrDefault(0)
        if (read < 4) return ImageFormat.UNKNOWN

        if (startsWith(head, read, BOOT_MAGIC)) return ImageFormat.BOOT
        if (startsWith(head, read, VBMETA_MAGIC)) return ImageFormat.VBMETA
        if (startsWith(head, read, SPARSE_MAGIC)) return ImageFormat.SPARSE

        // ext4 superblock magic 0xEF53 at byte offset 0x438, little endian.
        if (read >= 0x43A) {
            val lo = head[0x438].toInt() and 0xFF
            val hi = head[0x439].toInt() and 0xFF
            if (lo == 0x53 && hi == 0xEF) return ImageFormat.EXT4
        }

        // erofs superblock magic 0xE0F5E1E2 at byte offset 0x400, little endian.
        if (read >= 0x404) {
            val m = (head[0x400].toInt() and 0xFF) or
                ((head[0x401].toInt() and 0xFF) shl 8) or
                ((head[0x402].toInt() and 0xFF) shl 16) or
                ((head[0x403].toInt() and 0xFF) shl 24)
            if (m == 0xE0F5E1E2.toInt()) return ImageFormat.EROFS
        }

        return ImageFormat.RAW
    }

    /** True when [format] is plausible for [slot]. */
    fun isPlausible(slot: ImageSlot, format: ImageFormat): Boolean = when (slot) {
        ImageSlot.STOCK_BOOT, ImageSlot.ROOT_BOOT -> format == ImageFormat.BOOT
        ImageSlot.VBMETA -> format == ImageFormat.VBMETA
        // A GSI or an empty partition image is normally sparse, but a raw ext4/erofs
        // image is equally valid depending on how it was produced.
        ImageSlot.GSI, ImageSlot.EMPTY_PARTITION -> format != ImageFormat.BOOT &&
            format != ImageFormat.VBMETA &&
            format != ImageFormat.UNKNOWN
    }

    /** Human sentence for a mismatch, or null when the format fits the slot. */
    fun mismatchNote(slot: ImageSlot, format: ImageFormat): String? {
        if (isPlausible(slot, format)) return null
        return when (slot) {
            ImageSlot.STOCK_BOOT, ImageSlot.ROOT_BOOT ->
                "This is not a boot image (${format.label}). Select the boot partition image."
            ImageSlot.VBMETA ->
                "This is not a vbmeta image (${format.label}). Select the AVB0 image."
            else ->
                "This does not look like a partition image (${format.label})."
        }
    }

    private fun startsWith(buf: ByteArray, len: Int, magic: ByteArray): Boolean {
        if (len < magic.size) return false
        for (i in magic.indices) if (buf[i] != magic[i]) return false
        return true
    }
}
