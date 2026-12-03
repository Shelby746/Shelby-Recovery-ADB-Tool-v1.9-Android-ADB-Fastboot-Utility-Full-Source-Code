package com.shelby.adb.tool.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.shelby.adb.tool.core.AdbBackend
import com.shelby.adb.tool.core.AdbKeyManager
import com.shelby.adb.tool.core.Config
import com.shelby.adb.tool.core.FastbootBackend
import com.shelby.adb.tool.core.FirmwareAnalyzer
import com.shelby.adb.tool.core.FirmwareInfo
import com.shelby.adb.tool.core.FlashStep
import com.shelby.adb.tool.core.ImageFormat
import com.shelby.adb.tool.core.ImageInspector
import com.shelby.adb.tool.core.LogEntry
import com.shelby.adb.tool.core.TerminalPanel
import com.shelby.adb.tool.core.UsbDetector
import com.shelby.adb.tool.core.UsbDeviceInfo
import com.shelby.adb.tool.core.UsbDeviceType
import com.shelby.adb.tool.core.UsbPermissionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

enum class Screen { HOME, USB, ADB, FASTBOOT, FLASHER, GSI, ROOT, EMPTY, ABOUT }

/**
 * A staged image file, keyed by what it is for rather than by when it was picked.
 *
 * The root, GSI and empty-partition flows all need more than one image live at once
 * (patched boot + vbmeta, gsi + boot + vbmeta, empty + gsi + boot + vbmeta), so the state
 * holds a map instead of a single "last picked file".
 */
enum class ImageSlot(val label: String) {
    STOCK_BOOT("stock boot"),
    ROOT_BOOT("root boot"),
    VBMETA("vbmeta"),
    GSI("gsi system"),
    EMPTY_PARTITION("empty partition")
}

data class StagedImage(
    val file: File,
    val format: ImageFormat
)

data class UiState(
    val screen: Screen = Screen.HOME,
    val devices: List<UsbDeviceInfo> = emptyList(),
    val selectedKey: String? = null,
    val adbConnected: Boolean = false,
    val fastbootConnected: Boolean = false,
    val busy: Boolean = false,
    val busyLabel: String = "",
    val firmware: FirmwareInfo? = null,
    val flashPlan: List<FlashStep> = emptyList(),
    val progress: Float? = null,
    val properties: Map<String, String> = emptyMap(),
    val fastbootInfo: Map<String, String> = emptyMap(),
    val adbSerial: String? = null,
    val fastbootSerial: String? = null,
    /** `bootloader` or `fastbootd` - the row on every flash screen shows which one is live. */
    val fastbootMode: String = "bootloader",
    val images: Map<ImageSlot, StagedImage> = emptyMap()
) {
    val selected: UsbDeviceInfo? get() = devices.firstOrNull { it.key == selectedKey }
    val adbDevices: List<UsbDeviceInfo> get() = devices.filter { it.deviceType == UsbDeviceType.ADB }
    val fastbootDevices: List<UsbDeviceInfo>
        get() = devices.filter {
            it.deviceType == UsbDeviceType.FASTBOOT || it.deviceType == UsbDeviceType.FASTBOOTD
        }

    fun image(slot: ImageSlot): StagedImage? = images[slot]

    /** What the `Fastboot link` row on a flash screen shows: serial plus which stage is live. */
    val fastbootLink: String
        get() = fastbootSerial?.let { "$it · $fastbootMode" } ?: "not connected"
}

class ShelbyViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        /** How long to wait for the fastboot interface after a reboot-to-bootloader hop. */
        const val FASTBOOT_WAIT_MS = 45_000L

        /** How long to wait for fastbootd; it runs inside the system image and starts slower. */
        const val FASTBOOTD_WAIT_MS = 90_000L

        /**
         * Partitions that live inside the super partition on a dynamic-partition target.
         * Writing any of them from the bootloader fails - they only exist once fastbootd has
         * mapped them.
         */
        val LOGICAL_PARTITIONS = setOf(
            "system", "system_ext", "product", "vendor", "odm",
            "system_dlkm", "vendor_dlkm", "product_dlkm", "super"
        )
    }

    val terminal = TerminalPanel()
    private val detector = UsbDetector(application, terminal)
    private val keys = AdbKeyManager(application.filesDir)

    val adb = AdbBackend(detector, keys, terminal)
    val fastboot = FastbootBackend(detector, terminal)
    val analyzer = FirmwareAnalyzer(application, terminal)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    init {
        terminal.observe { entry ->
            _logs.value = (_logs.value + entry).takeLast(2000)
        }
        terminal.info("${Config.APP_FULL_NAME} started", mode = "app")
        detector.start()
        refreshDevices()
    }

    // ------------------------------------------------------------------ devices

    fun refreshDevices() {
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) { runCatching { detector.refresh() }.getOrDefault(emptyList()) }
            _state.value = _state.value.copy(devices = found)
        }
    }

    fun selectDevice(key: String?) {
        _state.value = _state.value.copy(selectedKey = key)
    }

    fun navigate(screen: Screen) {
        _state.value = _state.value.copy(screen = screen)
        if (screen == Screen.USB || screen == Screen.ADB || screen == Screen.FASTBOOT) {
            refreshDevices()
        }
    }

    fun clearLogs() {
        terminal.clear()
        _logs.value = emptyList()
    }

    fun logText(): String = terminal.exportText()

    // ------------------------------------------------------------------ connection

    fun connectAdb(info: UsbDeviceInfo) {
        val platform = detector.findPlatformDevice(info.key) ?: run {
            terminal.error("Device disappeared", device = info.serial, mode = "adb")
            return
        }
        setBusy("Connecting ADB...")
        detector.requestPermission(platform) { result ->
            when (result) {
                is UsbPermissionResult.Granted -> viewModelScope.launch {
                    val ok = withContext(Dispatchers.IO) { adb.attach(info, result.device) }
                    _state.value = _state.value.copy(
                        adbConnected = ok,
                        adbSerial = if (ok) info.serial else null,
                        busy = false,
                        busyLabel = ""
                    )
                }
                is UsbPermissionResult.Denied -> {
                    terminal.error("USB permission denied", device = info.serial, mode = "adb")
                    setBusy(null)
                }
                UsbPermissionResult.Detached -> {
                    terminal.error("Device detached during permission request", device = info.serial, mode = "adb")
                    setBusy(null)
                }
            }
        }
    }

    fun connectFastboot(
        info: UsbDeviceInfo,
        mode: String = "fastboot",
        onConnected: (() -> Unit)? = null
    ) {
        val platform = detector.findPlatformDevice(info.key) ?: run {
            terminal.error("Device disappeared", device = info.serial, mode = mode)
            return
        }
        setBusy("Connecting fastboot...")
        detector.requestPermission(platform) { result ->
            when (result) {
                is UsbPermissionResult.Granted -> viewModelScope.launch {
                    val ok = withContext(Dispatchers.IO) { fastboot.attach(info, result.device) }
                    _state.value = _state.value.copy(
                        fastbootConnected = ok,
                        fastbootSerial = if (ok) info.serial else null,
                        fastbootMode = if (ok && fastboot.inFastbootd()) "fastbootd" else "bootloader",
                        busy = false,
                        busyLabel = ""
                    )
                    if (ok) onConnected?.invoke()
                }
                is UsbPermissionResult.Denied -> {
                    terminal.error("USB permission denied", device = info.serial, mode = mode)
                    setBusy(null)
                }
                UsbPermissionResult.Detached -> {
                    terminal.error("Device detached during permission request", device = info.serial, mode = mode)
                    setBusy(null)
                }
            }
        }
    }

    /**
     * Bring the fastboot link up from a flashing screen.
     *
     * The GSI, Root/Unroot and Empty Partition screens carry no device list of their own, so the
     * bus is rescanned here and the first target that speaks fastboot is attached. If the phone
     * is only on the ADB link, it is hopped across to the bootloader and the bus is polled until
     * the fastboot interface appears — that is what makes the one-click buttons work on a phone
     * that was simply plugged in. [onReady] runs once the link is up, or straight away when it
     * already was.
     */
    fun ensureFastboot(mode: String, onReady: () -> Unit) {
        if (_state.value.fastbootConnected) {
            onReady()
            return
        }
        viewModelScope.launch {
            val direct = withContext(Dispatchers.IO) { scanFastboot() }
            if (direct != null) {
                connectFastboot(direct, mode, onReady)
                return@launch
            }

            if (!_state.value.adbConnected) {
                terminal.error(
                    "No fastboot device attached - plug the target in and put it in bootloader mode",
                    mode = mode
                )
                return@launch
            }

            terminal.info("Target is on ADB - rebooting it to the bootloader", mode = mode)
            withContext(Dispatchers.IO) { adb.reboot("bootloader") }
            _state.value = _state.value.copy(adbConnected = false, adbSerial = null, properties = emptyMap())

            val appeared = withContext(Dispatchers.IO) { waitForFastboot(FASTBOOT_WAIT_MS) }
            if (appeared == null) {
                terminal.error(
                    "Target did not reach fastboot within ${FASTBOOT_WAIT_MS / 1000}s - check the cable and the bootloader state",
                    mode = mode
                )
                return@launch
            }
            terminal.success("Fastboot interface up: ${appeared.serial}", mode = mode)
            connectFastboot(appeared, mode, onReady)
        }
    }

    /**
     * Silent variant used when a flashing screen opens: attach only if the permission is
     * already held, so the link row tells the truth without popping a system dialog.
     */
    fun linkFastbootIfPermitted(mode: String) {
        if (_state.value.fastbootConnected) return
        viewModelScope.launch {
            val target = withContext(Dispatchers.IO) { scanFastboot() } ?: return@launch
            val platform = detector.findPlatformDevice(target.key) ?: return@launch
            if (!detector.hasPermission(platform)) return@launch
            connectFastboot(target, mode)
        }
    }

    /** Rescan the bus and return the first target that speaks fastboot. */
    private fun scanFastboot(): UsbDeviceInfo? {
        val found = runCatching { detector.refresh() }.getOrDefault(emptyList())
        _state.value = _state.value.copy(devices = found)
        return found.firstOrNull { it.canTalkFastboot }
    }

    /**
     * Attach a fastboot target from inside a coroutine, waiting on the USB permission result.
     *
     * The flash sequences are one long coroutine, so they cannot use the callback form of
     * [connectFastboot]; this is the same hop with an await in front of it.
     */
    private suspend fun attachFastboot(info: UsbDeviceInfo, mode: String): Boolean {
        val platform = detector.findPlatformDevice(info.key) ?: run {
            terminal.error("Device disappeared", device = info.serial, mode = mode)
            return false
        }
        val result: UsbPermissionResult = suspendCancellableCoroutine { continuation ->
            detector.requestPermission(platform) { outcome -> continuation.resume(outcome) }
        }
        return when (result) {
            is UsbPermissionResult.Granted -> {
                val ok = withContext(Dispatchers.IO) { fastboot.attach(info, result.device) }
                _state.value = _state.value.copy(
                    fastbootConnected = ok,
                    fastbootSerial = if (ok) info.serial else null,
                    fastbootMode = if (ok && fastboot.inFastbootd()) "fastbootd" else "bootloader"
                )
                ok
            }
            is UsbPermissionResult.Denied -> {
                terminal.error("USB permission denied", device = info.serial, mode = mode)
                false
            }
            UsbPermissionResult.Detached -> {
                terminal.error("Device detached during permission request", device = info.serial, mode = mode)
                false
            }
        }
    }

    /**
     * Put the target into fastbootd when the sequence needs a logical partition written.
     *
     * A GSI lands in `system`, and `system` only exists inside the super partition once
     * fastbootd has mapped it. On a target without a super partition nothing happens and the
     * sequence carries on in the bootloader, which is where its partitions actually live.
     */
    private suspend fun ensureFastbootd(mode: String): Boolean {
        if (!fastboot.isConnected()) return false
        if (fastboot.inFastbootd()) return true

        val dynamic = withContext(Dispatchers.IO) { fastboot.isDynamic() }
        if (!dynamic) return true

        terminal.info("Target uses dynamic partitions - switching to fastbootd", mode = mode)
        val accepted = withContext(Dispatchers.IO) { fastboot.reboot("fastbootd") }
        _state.value = _state.value.copy(fastbootConnected = false, fastbootSerial = null)
        if (!accepted) {
            terminal.error(
                "The bootloader refused reboot-fastboot - this target has no fastbootd, so its " +
                    "logical partitions cannot be written from here",
                mode = mode
            )
            return false
        }

        val appeared = withContext(Dispatchers.IO) { waitForFastboot(FASTBOOTD_WAIT_MS) }
        if (appeared == null) {
            terminal.error(
                "Target did not reach fastbootd within ${FASTBOOTD_WAIT_MS / 1000}s - check the " +
                    "cable and the unlocked state, then retry",
                mode = mode
            )
            return false
        }

        if (!attachFastboot(appeared, mode)) return false
        if (!fastboot.inFastbootd()) {
            terminal.error(
                "Target rebooted but did not come up in fastbootd (is-userspace is not yes)",
                device = appeared.serial,
                mode = mode
            )
            return false
        }
        terminal.success("fastbootd link up: ${appeared.serial}", device = appeared.serial, mode = mode)
        return true
    }

    /** Poll the bus until a fastboot target shows up, or the deadline passes. */
    private fun waitForFastboot(timeoutMs: Long): UsbDeviceInfo? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val hit = runCatching { detector.refresh() }.getOrDefault(emptyList())
            if (hit.isNotEmpty()) _state.value = _state.value.copy(devices = hit)
            hit.firstOrNull { it.canTalkFastboot }?.let { return it }
            Thread.sleep(500)
        }
        return null
    }

    fun disconnectAdb() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { adb.detach() }
            _state.value = _state.value.copy(adbConnected = false, adbSerial = null, properties = emptyMap())
        }
    }

    fun disconnectFastboot() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { fastboot.detach() }
            _state.value = _state.value.copy(
                fastbootConnected = false,
                fastbootSerial = null,
                fastbootMode = "bootloader",
                fastbootInfo = emptyMap()
            )
        }
    }

    // ------------------------------------------------------------------ adb ops

    fun adbReadProperties() {
        setBusy("Reading properties...")
        viewModelScope.launch {
            val props = withContext(Dispatchers.IO) { adb.getProperties() }
            _state.value = _state.value.copy(properties = props, busy = false, busyLabel = "")
            terminal.info("Read ${props.size} properties", device = _state.value.adbSerial, mode = "adb")
        }
    }

    fun adbReboot(mode: String) {
        setBusy("Rebooting to $mode...")
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { adb.reboot(mode) }
            _state.value = _state.value.copy(
                busy = false,
                busyLabel = "",
                adbConnected = if (ok) false else _state.value.adbConnected,
                adbSerial = if (ok) null else _state.value.adbSerial
            )
        }
    }

    fun adbPush(local: File, remote: String) {
        setBusy("Pushing ${local.name}...")
        viewModelScope.launch {
            withContext(Dispatchers.IO) { adb.push(local, remote) }
            setBusy(null)
        }
    }

    fun adbPull(remote: String, destination: File) {
        setBusy("Pulling $remote...")
        viewModelScope.launch {
            withContext(Dispatchers.IO) { adb.pull(remote, destination) }
            setBusy(null)
        }
    }

    /** Resolve a sane on-device destination for a pull, then hand off to [adbPull]. */
    fun adbPullDefault(remote: String) {
        val app = getApplication<Application>()
        val root = app.getExternalFilesDir(null) ?: app.filesDir
        val name = remote.substringAfterLast('/').ifBlank { "pulled_${System.currentTimeMillis()}" }
        adbPull(remote, File(root, name))
    }

    fun adbShell(command: String) {
        setBusy("Running: $command")
        viewModelScope.launch {
            val output = withContext(Dispatchers.IO) { adb.shell(command) }
            if (output.isNotBlank()) {
                terminal.info(output.trim(), device = _state.value.adbSerial, mode = "adb")
            }
            setBusy(null)
        }
    }

    // ------------------------------------------------------------------ fastboot ops

    fun fastbootReadInfo() {
        setBusy("Reading fastboot variables...")
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) { fastboot.getDeviceInfo() }
            _state.value = _state.value.copy(fastbootInfo = info, busy = false, busyLabel = "")
        }
    }

    fun fastbootSetSlot(slot: String) {
        setBusy("Setting active slot...")
        viewModelScope.launch {
            withContext(Dispatchers.IO) { fastboot.setActiveSlot(slot) }
            setBusy(null)
        }
    }

    fun fastbootErase(partition: String) {
        setBusy("Erasing $partition...")
        viewModelScope.launch {
            withContext(Dispatchers.IO) { fastboot.erase(partition) }
            setBusy(null)
        }
    }

    fun fastbootReboot(mode: String) {
        setBusy("Rebooting to $mode...")
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { fastboot.reboot(mode) }
            _state.value = _state.value.copy(
                busy = false,
                busyLabel = "",
                fastbootConnected = if (ok) false else _state.value.fastbootConnected,
                fastbootSerial = if (ok) null else _state.value.fastbootSerial
            )
        }
    }

    fun fastbootFlashSingle(partition: String, file: File, mode: String = "fastboot") {
        setBusy("Flashing $partition...")
        viewModelScope.launch {
            terminal.info("${file.name} -> $partition", device = _state.value.fastbootSerial, mode = mode)
            val ok = withContext(Dispatchers.IO) {
                fastboot.flash(partition, file) { sent, total ->
                    _state.value = _state.value.copy(
                        progress = if (total > 0) (sent.toFloat() / total.toFloat()) else null
                    )
                }
            }
            if (ok) {
                terminal.success("Flashed $partition", device = _state.value.fastbootSerial, mode = mode)
            } else {
                terminal.error("Flash failed at $partition", device = _state.value.fastbootSerial, mode = mode)
            }
            _state.value = _state.value.copy(busy = false, busyLabel = "", progress = null)
        }
    }

    // ------------------------------------------------------------------ firmware

    fun loadFirmware(path: String?, uri: Uri?) {
        setBusy("Reading firmware package...")
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) {
                val selected = analyzer.selectFirmware(path, uri)
                if (selected.errors.isNotEmpty()) {
                    selected
                } else {
                    if (!analyzer.extractFirmware(selected) { line -> terminal.info(line, mode = "fastboot_flasher") }) {
                        selected
                    } else {
                        analyzer.analyzeFirmware(selected)
                    }
                }
            }
            val plan = if (info.images.isNotEmpty()) analyzer.buildFlashPlan(info, false) else emptyList()
            info.errors.forEach { terminal.error(it, mode = "fastboot_flasher") }
            _state.value = _state.value.copy(firmware = info, flashPlan = plan, busy = false, busyLabel = "")
        }
    }

    /** Drop the loaded package and its extracted images. */
    fun clearFirmware() {
        val info = _state.value.firmware ?: return
        info.workingDir?.let { dir -> runCatching { dir.deleteRecursively() } }
        _state.value = _state.value.copy(firmware = null, flashPlan = emptyList())
        terminal.info("Cleared firmware package: ${info.sourceLabel}", mode = "fastboot_flasher")
    }

    fun flashStockRom(forceSensitive: Boolean) {
        val firmware = _state.value.firmware ?: return
        val plan = analyzer.buildFlashPlan(firmware, forceSensitive)
        if (plan.isEmpty()) {
            terminal.error("Nothing to flash", mode = "fastboot_flasher")
            return
        }
        if (!_state.value.fastbootConnected) {
            terminal.error("No fastboot device connected", mode = "fastboot_flasher")
            return
        }

        setBusy("Flashing stock ROM...")
        viewModelScope.launch {
            // A stock package carries system / product / vendor, which are logical on every
            // dynamic-partition target. Hop to fastbootd first instead of failing on step 1.
            val needsFastbootd = plan.any { !it.skipped && it.partition in LOGICAL_PARTITIONS }
            if (needsFastbootd && !ensureFastbootd("fastboot_flasher")) {
                terminal.error("Flash not started - no writable link to the logical partitions", mode = "fastboot_flasher")
                _state.value = _state.value.copy(busy = false, busyLabel = "", progress = null)
                return@launch
            }

            withContext(Dispatchers.IO) {
                plan.forEachIndexed { index, step ->
                    if (step.skipped) {
                        terminal.skip(
                            "Skipped ${step.partition}: ${step.skipReason}",
                            device = _state.value.fastbootSerial,
                            mode = "fastboot_flasher"
                        )
                        return@forEachIndexed
                    }
                    val ok = fastboot.flash(step.partition, step.file) { sent, total ->
                        val stepFraction = if (total > 0) sent.toFloat() / total.toFloat() else 0f
                        _state.value = _state.value.copy(
                            progress = (index + stepFraction) / plan.count { !it.skipped }.coerceAtLeast(1)
                        )
                    }
                    if (!ok) {
                        terminal.error("Flash failed at ${step.partition} - aborting", mode = "fastboot_flasher")
                        return@withContext
                    }
                    terminal.success(
                        "Flashed ${step.partition}",
                        device = _state.value.fastbootSerial,
                        mode = "fastboot_flasher"
                    )
                }
                terminal.success("Stock ROM flash sequence complete", mode = "fastboot_flasher")
            }
            _state.value = _state.value.copy(busy = false, busyLabel = "", progress = null)
        }
    }

    // ------------------------------------------------------------------ misc

    /** Copy a picked image into cache so the fastboot layer always works with a real File. */
    fun stageImage(uri: Uri, slot: ImageSlot) {
        viewModelScope.launch {
            val staged = withContext(Dispatchers.IO) {
                runCatching {
                    val root = File(getApplication<Application>().cacheDir, Config.WORK_DIR_NAME)
                    root.mkdirs()
                    val raw = uri.lastPathSegment?.substringAfterLast('/')
                        ?: "image_${System.currentTimeMillis()}.img"
                    // Two slots can legitimately hold a file with the same name (stock and
                    // patched boot are usually both boot.img), so the slot is part of the
                    // on-disk name.
                    val target = File(root, "${slot.name.lowercase()}_$raw")
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    val format = ImageInspector.sniff(target)
                    terminal.info(
                        "Staged ${slot.label}: ${target.name} (${target.length()} bytes, ${format.label})",
                        mode = "app"
                    )
                    ImageInspector.mismatchNote(slot, format)?.let { note ->
                        terminal.warn(note, mode = "app")
                    }
                    StagedImage(target, format)
                }.getOrNull()
            }
            if (staged != null) {
                _state.value = _state.value.copy(images = _state.value.images + (slot to staged))
            } else {
                terminal.error("Could not read the selected ${slot.label} image", mode = "app")
            }
        }
    }

    /**
     * Drop a staged image.
     *
     * The cached copy is deleted too, so a wrong pick does not leave a stray file behind
     * in the working directory.
     */
    fun clearImage(slot: ImageSlot) {
        val staged = _state.value.images[slot] ?: return
        runCatching { staged.file.delete() }
        _state.value = _state.value.copy(images = _state.value.images - slot)
        terminal.info("Cleared ${slot.label}: ${staged.file.name}", mode = "app")
    }

    /**
     * Drop every staged image in one go, deleting the cached copies.
     */
    fun clearAllImages() {
        val staged = _state.value.images
        if (staged.isEmpty()) return
        staged.values.forEach { runCatching { it.file.delete() } }
        _state.value = _state.value.copy(images = emptyMap())
        terminal.info("Cleared all staged images (${staged.size})", mode = "app")
    }

    // ------------------------------------------------------------------ image flashing

    /** Flash one staged slot to one partition. */
    fun flashSlot(slot: ImageSlot, partition: String, mode: String) {
        val staged = _state.value.images[slot] ?: run {
            terminal.error("Select the ${slot.label} image first", mode = mode)
            return
        }
        fastbootFlashSingle(partition, staged.file, mode)
    }

    /**
     * Flash a fixed list of (slot, partition) pairs in order, aborting on the first failure.
     *
     * Progress is the fraction of the whole sequence, so the bar does not reset between
     * steps. Nothing is skipped silently: every step logs what it wrote and where.
     */
    fun flashSequence(mode: String, steps: List<Pair<ImageSlot, String>>) {
        val missing = steps.firstOrNull { _state.value.images[it.first] == null }
        if (missing != null) {
            terminal.error("Select the ${missing.first.label} image first", mode = mode)
            return
        }
        // These screens carry no device list, so the fastboot link is brought up here instead
        // of sending the user back to Fastboot Mode to connect by hand.
        ensureFastboot(mode) { runFlashSequence(mode, steps) }
    }

    private fun runFlashSequence(mode: String, steps: List<Pair<ImageSlot, String>>) {
        setBusy("Flashing ${steps.size} partition(s)...")
        viewModelScope.launch {
            // system / product / system_ext only exist inside super, so this sequence needs
            // fastbootd before the first byte is written. Doing it here, once, beats failing
            // step 1 with "not enough space".
            val needsFastbootd = steps.any { it.second in LOGICAL_PARTITIONS }
            if (needsFastbootd && !ensureFastbootd(mode)) {
                terminal.error("Sequence not started - no writable link to the logical partitions", mode = mode)
                _state.value = _state.value.copy(busy = false, busyLabel = "", progress = null)
                return@launch
            }

            withContext(Dispatchers.IO) {
                var failed = false
                for ((index, step) in steps.withIndex()) {
                    val (slot, partition) = step
                    val staged = _state.value.images[slot] ?: continue
                    terminal.info(
                        "Step ${index + 1}/${steps.size}: ${staged.file.name} -> $partition",
                        device = _state.value.fastbootSerial,
                        mode = mode
                    )
                    val ok = fastboot.flash(partition, staged.file) { sent, total ->
                        val stepFraction = if (total > 0) sent.toFloat() / total.toFloat() else 0f
                        _state.value = _state.value.copy(
                            progress = (index + stepFraction) / steps.size
                        )
                    }
                    if (!ok) {
                        terminal.error(
                            "Flash failed at $partition - sequence aborted, nothing after this was written",
                            device = _state.value.fastbootSerial,
                            mode = mode
                        )
                        failed = true
                        break
                    }
                    terminal.success(
                        "Flashed $partition",
                        device = _state.value.fastbootSerial,
                        mode = mode
                    )
                }
                if (!failed) terminal.success("Sequence complete", mode = mode)
            }
            _state.value = _state.value.copy(busy = false, busyLabel = "", progress = null)
        }
    }

    private fun setBusy(label: String?) {
        _state.value = _state.value.copy(busy = label != null, busyLabel = label ?: "")
    }

    override fun onCleared() {
        super.onCleared()
        detector.stop()
        adb.detach()
        fastboot.detach()
    }
}
