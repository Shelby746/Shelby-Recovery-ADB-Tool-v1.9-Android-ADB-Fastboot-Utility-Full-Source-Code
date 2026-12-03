<h1 align="center">Shelby Recovery ADB Tool v1.9</h1>

<p align="center">
  Native Android utility for ADB, Fastboot and firmware flashing over USB OTG.<br />
  No PC, no external ADB binary, no root required on the host device.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/platform-Android%207.0%2B-3DDC84?style=flat-square" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/language-Kotlin-7F52FF?style=flat-square" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/license-MIT-2ea44f?style=flat-square" alt="MIT license" />
</p>

<p align="center">
  <a href="../../releases">Releases</a> &nbsp;·&nbsp;
  <a href="#overview">Overview</a> &nbsp;·&nbsp;
  <a href="#features">Features</a> &nbsp;·&nbsp;
  <a href="#requirements">Requirements</a> &nbsp;·&nbsp;
  <a href="#build">Build</a>
</p>

---

## Overview

Shelby Recovery ADB Tool brings device management and flashing operations to an
Android phone acting as USB host. The ADB and Fastboot protocol stacks are
implemented natively over the Android USB Host API, so the app does not depend
on a desktop, an external `adb` binary, or root access on the phone running it.

The tooling is designed with Transsion devices (Infinix, TECNO, itel) in mind,
while the underlying protocol implementation stays generic.

## Features

### USB device manager

- Detect attached USB devices.
- Identify ADB, Fastboot, Fastbootd and MTP interfaces.
- Display device descriptors and interface information.

### ADB mode

- RSA authentication and connection handling.
- Shell command execution and property reads.
- File push and pull.
- Reboot into system, recovery, bootloader, sideload and Fastbootd.

### Fastboot mode

- Read Fastboot variables and inspect device slots.
- Flash and erase individual partitions.
- Switch active slots and reboot the device.

### Fastboot flasher

- Load and analyse stock firmware ZIP packages.
- Detect partition images and Transsion firmware layout.
- Flash supported images in sequence, skipping sensitive partitions by default.

### GSI flash

- Select a Generic System Image with matching boot and vbmeta images.
- Flash the required image sequence with automatic Fastboot connection.

### Root and unroot

- Flash patched boot and vbmeta images.
- Restore stock boot and vbmeta images.
- Manage image selection before flashing.

### Empty partition method

- Free `product` and `system_ext` partitions.
- Flash GSI images on devices with limited `super` partition space.

### Reliability

- Automatic ADB to bootloader and Fastbootd transitions.
- USB reconnection handling and image format detection.
- Live terminal log with per-step failure reporting.

## Requirements

- Android 7.0 or newer.
- USB OTG support and an OTG adapter or compatible cable.
- A target device exposing an ADB or Fastboot interface.
- USB debugging authorisation for ADB operations.

## Installation

1. Download the release APK from [Releases](../../releases).
2. Install it on the Android device.
3. Connect the target device through USB OTG.
4. Grant the requested USB permissions.
5. Authorise USB debugging on the target device when prompted.

## Repository layout

| Path | Contents |
| --- | --- |
| `Source/Shelby_v1.9_Android/` | Gradle project: Kotlin sources, Jetpack Compose UI, ADB and Fastboot protocol implementations |
| `APK/` | Release and debug APK builds |
| `CHANGELOG.md` | Version history |
| `VERIFICATION.md` | Build, checksum and signing certificate record |
| `SHA256SUMS.txt` | SHA-256 checksums for the APK builds |

## Build

- Kotlin
- Jetpack Compose
- Android USB Host API
- Native ADB and Fastboot protocol implementations
- Gradle

Open `Source/Shelby_v1.9_Android` in Android Studio, sync Gradle, and build the
debug or release variant. Release signing material is not published in this
repository.

## Warning

Flashing modifies device partitions. Incorrect images can cause boot loops or
device failure. Keep a backup of important data and stock firmware, use images
that match the device, and do not disconnect USB during a flash. Some operations
require Fastbootd support. Use the tool at your own risk.

## License

MIT — see [LICENSE.txt](LICENSE.txt).
