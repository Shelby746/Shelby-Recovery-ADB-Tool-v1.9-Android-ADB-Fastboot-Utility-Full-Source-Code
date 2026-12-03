package com.shelby.adb.tool.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.shelby.adb.tool.core.UsbDeviceInfo
import com.shelby.adb.tool.core.UsbDeviceType

@Composable
fun DeviceCard(
    device: UsbDeviceInfo,
    selected: Boolean,
    onSelect: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(ShelbyDimens.RadiusCard)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) ShelbyColors.Accent.copy(alpha = 0.07f) else ShelbyColors.Surface)
            .border(
                1.dp,
                if (selected) ShelbyColors.Accent.copy(alpha = 0.5f) else ShelbyColors.Border,
                shape
            )
            .clickable { onSelect() }
            .padding(ShelbyDimens.CardPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = device.serial,
                    style = MaterialTheme.typography.titleMedium,
                    color = ShelbyColors.TextPrimary
                )
                Spacer(Modifier.width(8.dp))
                Pill(device.deviceType.label, typeColor(device.deviceType))
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${device.vidPid}  ·  ${device.vendorLabel}  ·  ${device.interfaceCount} if",
                style = MaterialTheme.typography.labelSmall,
                color = ShelbyColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val product = device.product
            if (!product.isNullOrBlank()) {
                Text(
                    text = product,
                    style = MaterialTheme.typography.labelSmall,
                    color = ShelbyColors.TextSecondary
                )
            }
        }
        trailing?.invoke()
    }
}

fun typeColor(type: UsbDeviceType) = when (type) {
    UsbDeviceType.ADB -> ShelbyColors.Info
    UsbDeviceType.FASTBOOT, UsbDeviceType.FASTBOOTD -> ShelbyColors.Warning
    UsbDeviceType.MEDIATEK_BROM, UsbDeviceType.MEDIATEK_DA, UsbDeviceType.MEDIATEK_PRELOADER -> ShelbyColors.Danger
    else -> ShelbyColors.TextMuted
}

@Composable
fun UsbScreen(vm: ShelbyViewModel, state: UiState) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "USB Device Manager",
            subtitle = "${state.devices.size} target(s) on the bus",
            onBack = { vm.navigate(Screen.HOME) },
            trailing = { ActionPill("SCAN", { vm.refreshDevices() }, accent = true) }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShelbyDimens.Gutter)
        ) {
            Spacer(Modifier.height(ShelbyDimens.SpaceLg))

            if (state.devices.isEmpty()) {
                SectionCard {
                    EmptyHint(
                        "No USB targets detected. Connect the device with an OTG cable and tap SCAN."
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.devices.forEach { device ->
                        DeviceCard(
                            device = device,
                            selected = state.selectedKey == device.key,
                            onSelect = { vm.selectDevice(device.key) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            state.selected?.let { device ->
                SectionCard {
                    SectionLabel("DESCRIPTOR DETAIL")
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow("Serial", device.serial)
                    KeyValueRow("VID / PID", device.vidPid)
                    KeyValueRow("Vendor", device.vendorLabel)
                    KeyValueRow("Class", device.deviceType.label)
                    KeyValueRow("State", device.state.label)
                    KeyValueRow("Interfaces", device.interfaceCount.toString())
                    KeyValueRow("Device node", device.deviceName)
                    KeyValueRow("Last seen", device.lastSeen)
                    Spacer(Modifier.height(12.dp))
                    ActionRow(
                        "CONNECT ADB" to { vm.connectAdb(device) },
                        "CONNECT FASTBOOT" to { vm.connectFastboot(device) }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun AdbScreen(vm: ShelbyViewModel, state: UiState) {
    var remotePath by remember { mutableStateOf("/sdcard/") }
    var shellCommand by remember { mutableStateOf("getprop ro.product.model") }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "ADB Mode",
            subtitle = state.adbSerial?.let { "linked: $it" } ?: "no link",
            onBack = { vm.navigate(Screen.HOME) },
            trailing = {
                ActionPill(
                    if (state.adbConnected) "DROP" else "SCAN",
                    {
                        if (state.adbConnected) vm.disconnectAdb() else vm.refreshDevices()
                    },
                    accent = !state.adbConnected
                )
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShelbyDimens.Gutter)
        ) {
            Spacer(Modifier.height(ShelbyDimens.SpaceLg))

            if (!state.adbConnected) {
                SectionCard {
                    SectionLabel("SELECT AN ADB TARGET")
                    Spacer(Modifier.height(8.dp))
                    if (state.adbDevices.isEmpty()) {
                        EmptyHint(
                            "No ADB interface found. Enable USB debugging on the device, " +
                                "connect it, then tap SCAN."
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.adbDevices.forEach { device ->
                                DeviceCard(
                                    device = device,
                                    selected = false,
                                    onSelect = { vm.connectAdb(device) }
                                )
                            }
                        }
                    }
                }
            } else {
                SectionCard {
                    SectionLabel("SESSION")
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow("Device", state.adbSerial ?: "—")
                    KeyValueRow("Protocol", "ADB over USB bulk")
                    Spacer(Modifier.height(12.dp))
                    ActionRow(
                        "READ PROPERTIES" to { vm.adbReadProperties() },
                        "REBOOT SYSTEM" to { vm.adbReboot("system") }
                    )
                    Spacer(Modifier.height(8.dp))
                    ActionRow(
                        "→ RECOVERY" to { vm.adbReboot("recovery") },
                        "→ BOOTLOADER" to { vm.adbReboot("bootloader") }
                    )
                    Spacer(Modifier.height(8.dp))
                    ActionRow(
                        "→ SIDELOAD" to { vm.adbReboot("sideload") },
                        "→ FASTBOOTD" to { vm.adbReboot("fastbootd") }
                    )
                }

                Spacer(Modifier.height(12.dp))

                SectionCard {
                    SectionLabel("SHELL")
                    Spacer(Modifier.height(8.dp))
                    ShelbyTextField(
                        value = shellCommand,
                        onValueChange = { shellCommand = it },
                        placeholder = "shell command"
                    )
                    Spacer(Modifier.height(10.dp))
                    ActionRow(
                        "RUN" to { vm.adbShell(shellCommand) },
                        "GETPROP" to { vm.adbShell("getprop") }
                    )
                }

                Spacer(Modifier.height(12.dp))

                SectionCard {
                    SectionLabel("TRANSFER")
                    Spacer(Modifier.height(8.dp))
                    ShelbyTextField(
                        value = remotePath,
                        onValueChange = { remotePath = it },
                        placeholder = "/sdcard/file"
                    )
                    Spacer(Modifier.height(10.dp))
                    ActionRow(
                        "PULL" to { vm.adbPullDefault(remotePath) }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Push is wired to the backend; pick a local file from the Flasher tab or " +
                            "use the shell to move data.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ShelbyColors.TextMuted
                    )
                }

                if (state.properties.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    SectionCard {
                        SectionLabel("PROPERTIES (${state.properties.size})")
                        Spacer(Modifier.height(8.dp))
                        state.properties.entries.take(40).forEach { (key, value) ->
                            KeyValueRow(key, value)
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun FastbootScreen(vm: ShelbyViewModel, state: UiState) {
    var partition by remember { mutableStateOf("boot") }
    var slot by remember { mutableStateOf("a") }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Fastboot Mode",
            subtitle = state.fastbootSerial?.let { "linked: $it · ${state.fastbootMode}" } ?: "no link",
            onBack = { vm.navigate(Screen.HOME) },
            trailing = {
                ActionPill(
                    if (state.fastbootConnected) "DROP" else "SCAN",
                    {
                        if (state.fastbootConnected) vm.disconnectFastboot() else vm.refreshDevices()
                    },
                    accent = !state.fastbootConnected
                )
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShelbyDimens.Gutter)
        ) {
            Spacer(Modifier.height(ShelbyDimens.SpaceLg))

            if (!state.fastbootConnected) {
                SectionCard {
                    SectionLabel("SELECT A FASTBOOT TARGET")
                    Spacer(Modifier.height(8.dp))
                    if (state.fastbootDevices.isEmpty()) {
                        EmptyHint(
                            "No fastboot interface found. Reboot the target with " +
                                "`adb reboot bootloader`, connect it, then tap SCAN."
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.fastbootDevices.forEach { device ->
                                DeviceCard(
                                    device = device,
                                    selected = false,
                                    onSelect = { vm.connectFastboot(device) }
                                )
                            }
                        }
                    }
                }
            } else {
                SectionCard {
                    SectionLabel("SESSION")
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow("Device", state.fastbootSerial ?: "—")
                    KeyValueRow("Protocol", "fastboot over USB bulk")
                    Spacer(Modifier.height(12.dp))
                    ActionRow(
                        "READ VARIABLES" to { vm.fastbootReadInfo() },
                        "REBOOT" to { vm.fastbootReboot("system") }
                    )
                    Spacer(Modifier.height(8.dp))
                    ActionRow(
                        "→ BOOTLOADER" to { vm.fastbootReboot("bootloader") },
                        "→ RECOVERY" to { vm.fastbootReboot("recovery") }
                    )
                }

                Spacer(Modifier.height(12.dp))

                SectionCard {
                    SectionLabel("SLOT")
                    Spacer(Modifier.height(8.dp))
                    ShelbyTextField(value = slot, onValueChange = { slot = it }, placeholder = "a or b")
                    Spacer(Modifier.height(10.dp))
                    ActionRow(
                        "SET ACTIVE A" to { vm.fastbootSetSlot("a") },
                        "SET ACTIVE B" to { vm.fastbootSetSlot("b") }
                    )
                }

                Spacer(Modifier.height(12.dp))

                SectionCard {
                    SectionLabel("PARTITION OPS")
                    Spacer(Modifier.height(8.dp))
                    ShelbyTextField(
                        value = partition,
                        onValueChange = { partition = it },
                        placeholder = "partition name"
                    )
                    Spacer(Modifier.height(10.dp))
                    ActionRow(
                        "ERASE" to { vm.fastbootErase(partition) },
                        "REFRESH" to { vm.fastbootReadInfo() }
                    )
                    Spacer(Modifier.height(8.dp))
                    DangerNote(
                        "Erase writes nothing back - the partition is left empty until you flash it. " +
                            "Single-image flashing lives in the Flasher tab."
                    )
                }

                if (state.fastbootInfo.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    SectionCard {
                        SectionLabel("VARIABLES")
                        Spacer(Modifier.height(8.dp))
                        state.fastbootInfo.forEach { (key, value) ->
                            KeyValueRow(key, value)
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun ShelbyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.labelSmall,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.labelSmall,
                color = ShelbyColors.TextMuted
            )
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Ascii,
            capitalization = KeyboardCapitalization.None
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ShelbyColors.Accent,
            unfocusedBorderColor = ShelbyColors.Border,
            focusedTextColor = ShelbyColors.TextPrimary,
            unfocusedTextColor = ShelbyColors.TextPrimary,
            cursorColor = ShelbyColors.Accent
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
