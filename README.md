🚀 Shelby Recovery ADB Tool

A powerful native Android utility for ADB, Fastboot, USB device management and firmware flashing.

Shelby Recovery ADB Tool brings essential device management and flashing operations directly to Android. Built with Kotlin and Jetpack Compose, it communicates with connected devices through USB OTG without requiring a PC, external ADB binary or root access on the device running the tool.

Designed with Transsion devices in mind (Infinix, TECNO and itel), while keeping the underlying ADB and Fastboot protocol implementation generic.

✨ Features

📱 USB Device Manager

- Detect connected USB devices.
- Identify ADB, Fastboot, Fastbootd and MTP interfaces.
- Display USB device information and descriptors.

⚡ ADB Mode

- Connect and authenticate through RSA.
- Execute ADB shell commands.
- Read device properties.
- Push and pull files.
- Reboot into System, Recovery, Bootloader, Sideload and Fastbootd.

🔧 Fastboot Mode

- Read Fastboot variables.
- Inspect device slots.
- Flash individual partitions.
- Erase partitions.
- Switch active slots.
- Reboot device.

📦 Fastboot Flasher

- Load stock firmware ZIP files.
- Analyze firmware packages.
- Detect partition images.
- Identify Transsion firmware.
- Flash supported partition images in sequence.
- Skip sensitive partitions by default.

🌐 GSI Flash

- Select a Generic System Image.
- Select boot and vbmeta images.
- Flash the required image sequence.
- Automatic Fastboot connection.

🔓 Root / Unroot

- Flash patched boot and vbmeta images.
- Restore stock boot and vbmeta images.
- Manage image selections before flashing.

💾 Empty Partition Method

- Free product and system_ext partitions.
- Flash GSI images using the empty partition method.
- Designed for supported devices with limited available super partition space.

🛠️ Additional Improvements

- Automatic ADB-to-Bootloader switching.
- Automatic Fastbootd switching when required.
- USB reconnection handling.
- Image format detection.
- File selection and CLEAR options.
- CLEAR ALL support.
- Live terminal logs.
- Flash sequence failure reporting.

🆕 What's New in v1.9

- Automatic Fastbootd detection and switching.
- Improved USB connection handling.
- Automatic ADB-to-Bootloader transition.
- Self-connecting GSI, Root/Unroot and Empty Partition tools.
- Improved flashing sequence management.
- Better Fastboot connection status reporting.
- Improved error handling when Fastbootd is unavailable.

📋 Requirements

- Android 7.0 or newer.
- USB OTG support.
- USB OTG adapter or compatible connection.
- Target device with supported ADB or Fastboot interface.
- USB debugging authorization for ADB operations.

📥 Installation

1. Download the release APK.
2. Install Shelby Recovery ADB Tool on your Android device.
3. Connect the target device through USB OTG.
4. Grant the required USB permissions.
5. Authorize USB debugging on the target device when requested.

⚠️ Important Warning

- Flashing operations modify device partitions.
- Incorrect images can cause bootloops or device failure.
- Always keep a backup of important data and stock firmware.
- Use firmware and images compatible with your device.
- Do not disconnect USB during flashing.
- Some operations require a device that supports Fastbootd.
- Flashing sensitive partitions carries additional risks.

Use this tool at your own risk.

🏗️ Built With

- Kotlin
- Jetpack Compose
- Android USB Host API
- Native ADB Protocol
- Native Fastboot Protocol
- Gradle

📂 Project Structure

Shelby-Recovery-ADB-Tool/
│
├── APK/
│   ├── Shelby_ADB_Tool_v1.9-release.apk
│   └── Shelby_ADB_Tool_v1.9-debug.apk
│
├── Source/
│   └── Shelby_v1.9_Android/
│       ├── app/
│       ├── gradle/
│       ├── build.bat
│       ├── build.gradle.kts
│       └── README files
│
├── CHANGELOG.md
├── LICENSE
├── SHA256SUMS.txt
└── README.md

👨‍💻 Developer

Shelby

Independent Android tool development project.

📜 License

This project is licensed under the MIT License.

See the "LICENSE" (LICENSE) file for details.

⭐ Support the Project

If you find Shelby Recovery ADB Tool useful:

- Star this repository.
- Share the project.
- Report bugs and issues.
- Stay tuned for upcoming updates and releases.

---

Shelby Recovery ADB Tool — Android Device Management, Without a PC.

More updates and improvements are on the way! 🚀
