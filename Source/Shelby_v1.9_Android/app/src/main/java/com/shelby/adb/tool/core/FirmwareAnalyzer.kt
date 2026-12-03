package com.shelby.adb.tool.core

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class FirmwareInfo(
    val sourceLabel: String,
    var sourceType: String = "unknown",
    var brand: String? = null,
    var model: String? = null,
    var version: String? = null,
    var build: String? = null,
    val images: LinkedHashMap<String, File> = LinkedHashMap(),
    val scatterFiles: MutableList<File> = mutableListOf(),
    val metadataFiles: MutableList<File> = mutableListOf(),
    var workingDir: File? = null,
    val warnings: MutableList<String> = mutableListOf(),
    val errors: MutableList<String> = mutableListOf()
)

data class FlashStep(
    val partition: String,
    val file: File,
    val skipped: Boolean,
    val skipReason: String? = null
)

/**
 * Transsion stock-ROM inspection, ported from the v1.9 Python analyzer.
 *
 * Scope is deliberately narrow: unpack a ZIP (or accept a folder), find the partition images,
 * pull model/build hints out of any build.prop-like metadata, and refuse anything that is really
 * an SP Flash Tool package rather than a fastboot one.
 */
class FirmwareAnalyzer(
    private val context: Context,
    private val terminal: TerminalPanel
) {

    private val workRoot: File by lazy {
        File(context.cacheDir, Config.WORK_DIR_NAME).apply { mkdirs() }
    }

    /** Accept either a filesystem path or a SAF content Uri. */
    fun selectFirmware(path: String?, uri: Uri?): FirmwareInfo {
        if (uri != null) return selectFromUri(uri)
        if (path == null) return FirmwareInfo("(none)").apply { errors.add("No firmware path supplied") }

        val file = File(path)
        if (!file.exists()) {
            return FirmwareInfo(path).apply { errors.add("Path not found: $path") }
        }
        if (file.isDirectory) {
            return FirmwareInfo(path).apply {
                sourceType = "folder"
                workingDir = file
                detectBrandFromName(path)
            }
        }
        if (!file.extension.equals("zip", ignoreCase = true)) {
            return FirmwareInfo(path).apply { errors.add("Not a ZIP file: $path") }
        }
        return FirmwareInfo(path).apply {
            sourceType = "zip"
            detectBrandFromName(path)
        }
    }

    private fun selectFromUri(uri: Uri): FirmwareInfo {
        val label = uri.lastPathSegment ?: uri.toString()
        return runCatching {
            val cacheCopy = File(workRoot, "incoming_${System.currentTimeMillis()}.zip")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(cacheCopy).use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not open $uri")
            terminal.info("Staged ${cacheCopy.length()} bytes from picker", mode = "fastboot_flasher")
            FirmwareInfo(cacheCopy.absolutePath).apply {
                sourceType = "zip"
                detectBrandFromName(label)
                detectBrandFromName(cacheCopy.name)
            }
        }.getOrElse { error ->
            FirmwareInfo(label).apply { errors.add("Could not read selected file: ${error.message}") }
        }
    }

    private fun FirmwareInfo.detectBrandFromName(value: String) {
        val lowered = value.lowercase()
        Config.SUPPORTED_BRANDS.firstOrNull { lowered.contains(it.lowercase()) }?.let { brand = it }
    }

    fun extractFirmware(info: FirmwareInfo, onProgress: ((String) -> Unit)? = null): Boolean {
        if (info.sourceType != "zip") {
            info.workingDir = info.workingDir ?: File(info.sourceLabel)
            onProgress?.invoke("Folder firmware - no extraction needed")
            return true
        }

        val zip = File(info.sourceLabel)
        val safeName = zip.nameWithoutExtension.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
        val target = File(workRoot, "firmware_$safeName")
        if (target.exists()) target.deleteRecursively()
        target.mkdirs()

        var count = 0
        return runCatching {
            ZipInputStream(zip.inputStream().buffered()).use { stream ->
                while (true) {
                    val entry = stream.nextEntry ?: break
                    val name = entry.name.replace('\\', '/')

                    if (name.contains("..") || name.startsWith("/")) {
                        terminal.warn("Skipped unsafe zip entry: $name", mode = "fastboot_flasher")
                        stream.closeEntry()
                        continue
                    }
                    if (entry.isDirectory) {
                        File(target, name).mkdirs()
                        stream.closeEntry()
                        continue
                    }

                    val out = File(target, name)
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { output -> stream.copyTo(output) }
                    count++
                    if (count % 40 == 0) {
                        onProgress?.invoke("Extracted $count files...")
                    }
                    stream.closeEntry()
                }
            }
            info.workingDir = target
            info.sourceType = "extracted"
            onProgress?.invoke("Extracted $count files to ${target.name}")
            true
        }.getOrElse { error ->
            info.errors.add("Extraction failed: ${error.message}")
            terminal.error("Extraction failed: ${error.message}", mode = "fastboot_flasher")
            false
        }
    }

    fun analyzeFirmware(info: FirmwareInfo): FirmwareInfo {
        val root = info.workingDir ?: File(info.sourceLabel)
        if (!root.exists()) {
            info.errors.add("Firmware root not found: ${root.absolutePath}")
            return info
        }

        val files = root.walkTopDown().filter { it.isFile }.toList()

        files.forEach { file ->
            val name = file.name.lowercase()

            if (name.contains("scatter") && (name.endsWith(".txt") || name.endsWith(".mtk") || name.endsWith(".info"))) {
                info.scatterFiles.add(file)
            }
            if (name.endsWith(".json") || name.endsWith(".xml") || name.endsWith(".prop") || name.endsWith(".txt")) {
                if (listOf("build", "prop", "version", "info").any { name.contains(it) }) {
                    info.metadataFiles.add(file)
                }
            }
            if (name.endsWith(".img") || name.endsWith(".bin")) {
                val partition = file.nameWithoutExtension.lowercase()
                info.images.putIfAbsent(partition, file)
            }
        }

        if (info.brand == null) {
            detectBrandFromContents(root)?.let { info.brand = it }
        }

        info.metadataFiles.take(60).forEach { metadata ->
            runCatching {
                val text = metadata.readText().take(512 * 1024)
                if (info.model == null) {
                    Regex("ro\\.product\\.(?:model|name)\\s*[=:]\\s*(\\S+)").find(text)?.let {
                        info.model = it.groupValues[1]
                    }
                }
                if (info.version == null) {
                    Regex("ro\\.build\\.version\\.release\\s*[=:]\\s*(\\S+)").find(text)?.let {
                        info.version = it.groupValues[1]
                    }
                }
                if (info.build == null) {
                    Regex("ro\\.build\\.display\\.id\\s*[=:]\\s*(\\S+)").find(text)?.let {
                        info.build = it.groupValues[1]
                    }
                }
            }
        }

        terminal.info(
            "Analysis: ${info.images.size} image(s), ${info.scatterFiles.size} scatter, ${info.metadataFiles.size} metadata",
            mode = "fastboot_flasher"
        )
        return info
    }

    private fun detectBrandFromContents(root: File): String? {
        val votes = mutableMapOf("infinix" to 0, "tecno" to 0, "itel" to 0)
        root.walkTopDown()
            .filter { it.isFile }
            .take(40)
            .forEach { file ->
                runCatching {
                    val text = file.readText().take(64 * 1024).lowercase()
                    votes.keys.forEach { brand -> if (text.contains(brand)) votes[brand] = votes[brand]!! + 1 }
                }
            }
        val best = votes.maxByOrNull { it.value } ?: return null
        return if (best.value > 0) best.key.uppercase() else null
    }

    fun isNonFastbootPackage(info: FirmwareInfo): Pair<Boolean, String> {
        val root = info.workingDir ?: return false to ""

        val hit = root.walkTopDown()
            .filter { it.isFile }
            .firstOrNull { file ->
                val name = file.name.lowercase()
                Config.NON_FASTBOOT_INDICATORS.any { name.contains(it) }
            }
        if (hit != null) {
            return true to
                "Firmware contains '${hit.name}' which needs a MediaTek Download Agent / " +
                "SP Flash Tool - not pure Fastboot."
        }

        if (info.scatterFiles.isNotEmpty()) {
            return true to
                "Scatter file detected - this package is built for MediaTek SP Flash Tool, " +
                "not generic Fastboot. Do not force it through Fastboot."
        }

        return false to ""
    }

    fun validateFlashPlan(info: FirmwareInfo): Triple<Boolean, String, List<String>> {
        val warnings = mutableListOf<String>()

        if (info.images.isEmpty()) {
            return Triple(false, "No partition images found in firmware", warnings)
        }

        info.images.keys.filter { it in Config.SENSITIVE_PARTITIONS }.forEach { partition ->
            warnings.add("Sensitive partition '$partition' detected - will be skipped unless forced")
        }
        if (info.scatterFiles.isEmpty()) {
            warnings.add("No scatter file detected - partition mapping may be incomplete")
        }
        if (info.brand == null) {
            warnings.add("Brand not detected - firmware compatibility cannot be verified")
        }
        warnings.add(
            "Brand/model detection is only a preliminary hint - verify device compatibility " +
                "before flashing"
        )

        return Triple(true, "Flash plan validated", warnings)
    }

    /** Ordered flash plan. Sensitive partitions are marked skipped rather than dropped. */
    fun buildFlashPlan(info: FirmwareInfo, forceSensitive: Boolean): List<FlashStep> =
        info.images.map { (partition, file) ->
            val sensitive = partition in Config.SENSITIVE_PARTITIONS
            val skipByDefault = partition in Config.SKIPPED_BY_DEFAULT
            when {
                skipByDefault && !forceSensitive ->
                    FlashStep(partition, file, true, "Sensitive partition skipped by default")
                sensitive && !forceSensitive ->
                    FlashStep(partition, file, true, "Sensitive partition requires explicit force")
                else -> FlashStep(partition, file, false)
            }
        }
}
