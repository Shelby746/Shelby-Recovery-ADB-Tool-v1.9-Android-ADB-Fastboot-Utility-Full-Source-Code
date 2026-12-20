<div align="center">
  <img src="https://capsule-render.vercel.app/api?type=waving&color=0:0A84FF,100:6C5CE7&height=210&section=header&text=SHELBY%20RECOVERY%20ADB%20TOOL&fontSize=48&fontColor=ffffff&animation=fadeIn&fontAlignY=36&desc=Android%207.0%2B%20%E2%80%A2%20Native%20ADB%20%26%20Fastboot%20over%20USB%20OTG&descAlignY=58&descSize=17" width="100%" alt="SHELBY RECOVERY ADB TOOL — Android 7.0+ • Native ADB & Fastboot over USB OTG" />
</div>

<div align="center">
  <img src="https://readme-typing-svg.demolab.com?font=Fira+Code&weight=600&size=19&pause=1200&color=0A84FF&center=true&vCenter=true&width=680&lines=Native%20ADB%20and%20Fastboot%20over%20USB%20OTG;No%20PC%20%E2%80%A2%20No%20external%20ADB%20binary;GSI%20flash%20%E2%80%A2%20Root%20and%20unroot;Kotlin%20%E2%80%A2%20Jetpack%20Compose" alt="Typing animation" />
</div>

<h1 align="center">Shelby Recovery ADB Tool</h1>

<p align="center">
  Native Android utility for ADB, Fastboot and firmware flashing over USB OTG.<br />
  No PC, no external ADB binary, no root required on the host device.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android%207.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Version%201.9-0A84FF?style=for-the-badge&logo=statuspage&logoColor=white" alt="Version 1.9" />
  <a href="LICENSE.txt"><img src="https://img.shields.io/badge/License-MIT-2EA44F?style=for-the-badge&logo=opensourceinitiative&logoColor=white" alt="MIT license" /></a>
</p>

<p align="center">
  <a href="../../releases">Releases</a> &nbsp;·&nbsp;
  <a href="#features">Features</a> &nbsp;·&nbsp;
  <a href="#download">Download</a> &nbsp;·&nbsp;
  <a href="#build-from-source">Build</a> &nbsp;·&nbsp;
  <a href="#verification">Verification</a> &nbsp;·&nbsp;
  <a href="#troubleshooting">Troubleshooting</a>
</p>

---

## Overview

Shelby Recovery ADB Tool brings device management and flashing operations to an
Android phone acting as USB host. The ADB and Fastboot protocol stacks are
implemented natively over the Android USB Host API, so the app does not depend on
a desktop, an external `adb` binary, or root access on the phone running it.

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

## Download

| Artifact | Size | SHA-256 |
| --- | --- | --- |
| [`Shelby_ADB_Tool_v1.9-release.apk`](APK/Shelby_ADB_Tool_v1.9-release.apk) | 6.6 MB | `0318cd2e813f8a736cc9fb5dbedfeb0c414f5a335330e21374ee6f149356d9e7` |
| [`Shelby_ADB_Tool_v1.9-debug.apk`](APK/Shelby_ADB_Tool_v1.9-debug.apk) | 9.8 MB | `597ec2d27d659d3ddbc584bd3f95ac879be39e912b9492bf90971e78f4f9dabe` |
| [`Shelby_v1.9_Android_source.zip`](Shelby_v1.9_Android_source.zip) | 869 KB | `452eec051700692a21d00585e1bab61d7b9556059515b16e8eef2a1d96bcaaef` |
| [`Shelby_ADB_Tool_v1.9_final.zip`](https://github.com/Shelby746/Shelby-Recovery-ADB-Tool-v1.9-Android-ADB-Fastboot-Utility-Full-Source-Code/releases/download/Source_release/Shelby_ADB_Tool_v1.9_final.zip) | 17.6 MB | `5cf073ceff7139516e7e0dae3b2890783287ad50eb75c8f2ab70c29b5f15575d` |

The APKs, source archive and checksum file are committed in this repository. The
release ZIP on the [Releases page](../../releases/tag/Source_release) bundles the
same material for a single download.

### Verify a download

```powershell
Get-FileHash .\APK\Shelby_ADB_Tool_v1.9-release.apk -Algorithm SHA256
Get-FileHash .\Shelby_v1.9_Android_source.zip -Algorithm SHA256
```

The expected values are also in [SHA256SUMS.txt](SHA256SUMS.txt).

## Install

1. Download the release APK from Releases or use `APK/Shelby_ADB_Tool_v1.9-release.apk`.
2. Allow installation from unknown sources for the browser or file manager used
   to open the APK.
3. Install the APK and grant storage access.
4. Connect the target device through a USB OTG adapter.
5. Grant the USB permission dialog and authorise USB debugging on the target when
   prompted.

The debug APK is for development only and is signed with the debug key. Use the
release APK for normal device work.

## Build from source

### Requirements

| Requirement | Version |
| --- | --- |
| JDK | 17 |
| Android SDK | compileSdk 35, build tools 35.0.0 |
| Gradle | Wrapper included in the project |
| Minimum device | Android 7.0 (API 24) |

### Debug build

```bat
cd Source\Shelby_v1.9_Android
gradlew.bat assembleDebug
```

The APK is written to `app\build\outputs\apk\debug\`.

### Release build

```bat
cd Source\Shelby_v1.9_Android
gradlew.bat assembleRelease
```

Release signing material is not published. When `keystore.properties` is absent,
the release build falls back to the debug signing key so the project still
compiles. A build signed that way is installable but is not the published binary;
compare the certificate before treating it as a replacement.

### Package facts

| Property | Value |
| --- | --- |
| Application ID | `com.shelby.adb.tool` |
| Version | 1.9 (versionCode 190) |
| minSdk / targetSdk / compileSdk | 24 / 35 / 35 |
| ABIs | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` |
| Launch activity | `com.shelby.adb.tool/.MainActivity` |

## How the USB stack works

The app enumerates USB interfaces through the Android USB Host API and claims the
ADB or Fastboot interface directly. There is no subprocess and no bundled
platform-tools binary.

- **ADB** uses the standard packet framing, RSA authentication and shell service.
  File transfer and reboot commands run over the same connection.
- **Fastboot** uses the bootloader protocol for `getvar`, `flash`, `erase` and slot
  changes.
- **Fastbootd** is entered automatically when the target reports a `super`
  partition and the sequence touches a logical partition such as `system`,
  `product` or `system_ext`. The app issues `reboot-fastboot`, waits up to 90
  seconds for the interface, reattaches and writes once the link is back.
- A bootloader that refuses `reboot-fastboot` aborts the sequence before the first
  write with a named reason instead of failing halfway through.

The terminal log records each step and keeps the target's own error text.

## Repository layout

| Path | Contents |
| --- | --- |
| `Source/Shelby_v1.9_Android/` | Gradle project: Kotlin sources, Compose UI, ADB and Fastboot protocol implementations |
| `APK/` | Release and debug APK builds |
| `CHANGELOG.md` | Version history, including the fastbootd work in 1.9 |
| `VERIFICATION.md` | Build, checksum and signing certificate record |
| `SHA256SUMS.txt` | SHA-256 checksums for the APK builds and source archive |
| `Shelby_v1.9_Android_source.zip` | Source archive of the Gradle project |

## Verification

The published release APK is signed with the Shelby release key. The certificate
digest is recorded in [VERIFICATION.md](VERIFICATION.md):

| Field | Value |
| --- | --- |
| Subject | `CN=Shelby, OU=Android, O=Shelby, L=Kochi, ST=Kerala, C=IN` |
| Certificate SHA-256 | `7a0c943f06d51d7b992c8797c006e7f1e4bc1990ad8215e8e3e48e1185e87f3f` |
| Certificate SHA-1 | `eb4410d985f9531ba7fd4b6bbc1d381cec40e041` |

```bat
apksigner verify --print-certs APK\Shelby_ADB_Tool_v1.9-release.apk
```

The v1.9 fastbootd hop was not exercised on a physical target during packaging.
That limit is stated in `VERIFICATION.md`; the rest of the device record in that
file comes from the previous build of the same 1.9 tree.

## Requirements

- Android 7.0 or newer on the host phone.
- USB host (OTG) support and an OTG adapter or compatible cable.
- A target device exposing an ADB or Fastboot interface.
- USB debugging authorisation for ADB operations.

## Troubleshooting

<details>
<summary>The device list stays empty.</summary>

Confirm the phone supports USB host mode, the adapter is an OTG adapter, and the
cable carries data. Some targets need to be connected after the app is open; use
the rescan action in the USB screen. For Fastboot work, put the target in the
bootloader first.
</details>

<details>
<summary>ADB authorisation never appears.</summary>

Enable USB debugging on the target, revoke the existing USB debugging
authorisations, reconnect, and accept the new RSA prompt. A charge-only cable or
a hub that does not pass data will also prevent the prompt.
</details>

<details>
<summary>A flash stops with a partition or space error.</summary>

Check that the image matches the target's partition layout and Android version.
On dynamic-partition targets, logical partitions require Fastbootd; the app
enters it automatically when the target reports `super`, but a bootloader without
Fastbootd support cannot complete that step.
</details>

<details>
<summary>Can I use the debug APK for real work?</summary>

It installs and runs, but it is signed with the debug key and is not the verified
release binary. Use the release APK and check its SHA-256.
</details>

<details>
<summary>Where is the 2.0 Android build?</summary>

The 2.0 trial APK is published in the
[Shelby Recovery Tool — Android](https://github.com/Shelby746/shelby-recovery-tool-android)
repository. This repository holds the 1.9 source release.
</details>

## Related builds

| Build | Platform | Where |
| --- | --- | --- |
| Shelby Recovery Tool 2.2 | Windows x64 | [Python and PySide6 desktop application](https://github.com/Shelby746/Shelby_Recovery_Tool_V2.2_Source) |
| Shelby Recovery Tool 2.0 | Android | [Trial APK](https://github.com/Shelby746/shelby-recovery-tool-android) |
| Shelby Recovery Tool 1.0.0 | Linux x64 | [Electron bundle](https://github.com/Shelby746/shelby-recovery-tool-linux-version) |
| SHELBY VIBECODER 02 | Windows x64 | [Desktop agent console](https://github.com/Shelby746/Shelby-VibeCode-21) |

## Warning

Flashing modifies device partitions. Incorrect images can cause boot loops or
device failure. Keep a backup of important data and stock firmware, use images
that match the device, and do not disconnect USB during a flash. Some operations
require Fastbootd support. Use the tool at your own risk.

## License

MIT — see [LICENSE.txt](LICENSE.txt). Copyright (c) 2026 Shelby.
