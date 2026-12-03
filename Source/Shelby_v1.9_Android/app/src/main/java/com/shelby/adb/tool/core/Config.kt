package com.shelby.adb.tool.core

/** Static configuration and device hints, mirroring the v1.9 Python source. */
object Config {

    const val APP_NAME = "Shelby Recovery ADB Tool"
    const val APP_VERSION = "v1.9"
    const val APP_FULL_NAME = "$APP_NAME $APP_VERSION"

    val SUPPORTED_BRANDS = listOf("INFINIX", "TECNO", "ITEL")

    /** Partitions that require an explicit extra confirmation before flashing. */
    val SENSITIVE_PARTITIONS = setOf(
        "preloader", "bootloader", "gpt", "partition", "userdata",
        "metadata", "nvram", "nvdata", "protect_f", "protect_s"
    )

    /** Partitions never written by the stock-ROM flasher. */
    val SKIPPED_BY_DEFAULT = setOf("userdata", "metadata", "nvram", "nvdata")

    val DESTRUCTIVE_COMMANDS = setOf("erase", "flash")

    /** USB interface markers used by the Android debug bridge / fastboot. */
    const val ADB_INTERFACE_CLASS = 0xFF
    const val ADB_INTERFACE_SUBCLASS = 0x42
    const val ADB_INTERFACE_PROTOCOL = 0x01
    const val FASTBOOT_INTERFACE_PROTOCOL = 0x03
    const val VENDOR_SPECIFIC_CLASS = 0xFF

    /** ADB packet commands. These cannot be `const` - the hex literals need a sign fix-up. */
    val A_SYNC = 0x434E5953.toInt()
    val A_CNXN = 0x4E584E43.toInt()
    val A_OPEN = 0x4E45504F.toInt()
    val A_OKAY = 0x59414B4F.toInt()
    val A_CLSE = 0x45534C43.toInt()
    val A_WRTE = 0x45545257.toInt()
    val A_AUTH = 0x48545541.toInt()
    val A_STLS = 0x534C5453.toInt()

    const val A_VERSION_MIN = 0x01000000
    const val A_VERSION_SKIP_CHECKSUM = 0x01000001

    const val AUTH_TOKEN = 1
    const val AUTH_SIGNATURE = 2
    const val AUTH_RSAPUBLICKEY = 3

    /**
     * Advertised host features - empty on purpose.
     *
     * adbd only switches to shell_v2 / sendrecv_v2 framing when it sees `features=...` in the CNXN
     * banner. This implementation speaks plain `shell:` and plain `sync:` framing, so negotiating
     * no features at all is the only way to guarantee the device never changes framing mid-session.
     */
    const val ADB_HOST_FEATURES = ""

    const val ADB_MAX_DATA = 256 * 1024
    const val ADB_DEFAULT_MAX_DATA = 4096

    /** MediaTek boot stages, matched on VID/PID. */
    val MEDIATEK_HINTS = mapOf(
        (0x0E8D to 0x0003) to UsbDeviceType.MEDIATEK_PRELOADER,
        (0x0E8D to 0x2000) to UsbDeviceType.MEDIATEK_PRELOADER,
        (0x0E8D to 0x2008) to UsbDeviceType.MEDIATEK_BROM,
        (0x0E8D to 0x3329) to UsbDeviceType.MEDIATEK_DA
    )

    /**
     * PID tables used only when the descriptors carry no vendor-specific interface.
     *
     * 0x18D1:0x4EE0 is Google *fastboot* - it must not appear in ADB_HINTS, or the first-match
     * order in [UsbDetector.classify] would label a bootloader as a debug bridge.
     */
    val ADB_HINTS = mapOf(
        (0x18D1 to 0x4EE2) to UsbDeviceType.ADB,
        (0x18D1 to 0x4EE7) to UsbDeviceType.ADB,
        (0x0BB4 to 0x0C02) to UsbDeviceType.ADB,
        (0x04E8 to 0x6860) to UsbDeviceType.ADB,
        (0x2717 to 0xFF48) to UsbDeviceType.ADB
    )

    val FASTBOOT_HINTS = mapOf(
        (0x18D1 to 0x4EE0) to UsbDeviceType.FASTBOOT,
        (0x18D1 to 0xD00D) to UsbDeviceType.FASTBOOT,
        (0x0BB4 to 0x0FFF) to UsbDeviceType.FASTBOOT,
        (0x0489 to 0xE0E7) to UsbDeviceType.FASTBOOT,
        (0x2717 to 0xFF40) to UsbDeviceType.FASTBOOT
    )

    /** Human-readable vendor names for the device list. */
    val VENDOR_NAMES = mapOf(
        0x0E8D to "MediaTek",
        0x18D1 to "Google",
        0x04E8 to "Samsung",
        0x0BB4 to "HTC",
        0x0489 to "Sony",
        0x2717 to "Xiaomi",
        0x12D1 to "Huawei",
        0x22D9 to "OPPO",
        0x2A70 to "OnePlus",
        0x05C6 to "Qualcomm",
        0x1004 to "LG",
        0x0FCE to "Sony Ericsson",
        0x1EBF to "Transsion"
    )

    val TRANSSION_KEYWORDS = listOf(
        "infinix", "tecno", "itel", "transsion",
        "xos", "hios", "stock", "firmware", "rom", "official"
    )

    val NON_FASTBOOT_INDICATORS = listOf(
        "mtk_all_in_one_da", "mtk_android_scatter", "preloader"
    )

    const val WORK_DIR_NAME = "shelby_work"
    const val ADB_KEY_FILE = "adbkey.pem"
}
