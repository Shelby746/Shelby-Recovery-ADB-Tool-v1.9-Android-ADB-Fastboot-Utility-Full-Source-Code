# Shelby Recovery ADB Tool v1.1 — Android build

This is the **native Android app**, not the Python CLI. New package identity for this build
(`com.shelby.adb.tool`), rebuilt from scratch in Kotlin + Jetpack Compose.

`versionCode = 20`, `versionName = "1.1"`. The 1.9 folder name is kept so the existing build
scripts and `C:\work` mirror keep working; the app itself reports v1.1.

## Why native instead of the Python source

The `Shelby_v1.9_Working_Source` tree is a command-line Python program:

- `shelba.py` is an `input()`/`print()` menu loop
- every backend shells out to the `adb` and `fastboot` **binaries**
- `buildozer.spec` targets `p4a.bootstrap = sdl2`

None of that survives contact with Android:

| Problem | Detail |
|---|---|
| `input()` on Android | There is no stdin. An SDL2-bootstrap APK would launch to a black screen and block forever on the first prompt. |
| `adb` binary | Not present in an APK sandbox. Even bundled, it needs `/dev/bus/usb` raw access, which is root-only on Android. |
| `fastboot` binary | Same. |
| p4a on Windows | Python-for-Android explicitly does not support Windows hosts. |
| v1.7 precedent | The shipped v1.7 APK is a native Kotlin app (`MainActivity`, `RootUnrootActivity`, `GsiMethodActivity`, `AboutActivity`, `android.hardware.usb.host` required, compileSdk 35) — not Kivy, not Chaquopy. |

So the Android build keeps the feature model and drops the shell-out architecture. Both protocols
are spoken directly over USB bulk endpoints.

## What changed in v1.1

| Area | Change |
|---|---|
| Palette | Monochrome AMOLED. Canvas `#000000`, surface `#070707`, raised `#111111`, hairline `#1E1E1E`. **No hue anywhere** — hierarchy is luminance, weight and borders only. Primary emphasis is a solid white fill with black text. |
| Menu tiles | The coloured accent rail is gone. Every tile is a plain black card with a hairline edge, white title, grey description and a chevron. |
| Log panel | Mounted on tool screens only — never on the mode list. Collapsed it is one row: status dot, last message, `LOG n`, chevron. Tapped it expands to the log list with `CLR` / `SAVE`, scrolled to the newest line (`scrollToItem`, not `animateScrollToItem` — the animated call is cancelled on first layout). The list is capped at a quarter of the screen. |
| One-click flash | Root, Unroot, GSI and Empty Partition each run a fixed sequence from one button. Progress is the fraction of the whole sequence, and the sequence aborts at the first failed partition. |
| Image slots | Root, GSI and Empty Partition stage several images at once. Every pick sniffs the file magic (boot, vbmeta, sparse, ext4, erofs) and warns when the file cannot belong to that slot. |
| Spacing | `ShelbyDimens` is the single source of every gutter, gap, radius and hit target. No raw `dp` literals in screen layout. |
| Headers | Titles capped at 19sp so a long title never ellipsizes against a trailing action pill. |
| Status | Four-up `StatusStrip` with hairline dividers replaces the floating stat chips — fixes the ragged right edge and the `FASTBOOT` label overflow. |
| Actions | `ActionRow` chunks two per line with equal `weight(1f)`, so three-action rows render 2 + 1 instead of ellipsizing. |
| Back | `BackHandler` in `ShelbyRoot`: hardware back returns to the mode list from any tool, and collapses an open terminal first. Only the mode list hands control back to the system. |
| Icon | Adaptive launcher icon built from the portrait, face anchored inside the 72dp safe zone at every density, radial fade to black so no launcher mask meets a hard edge. |
| Chrome | Window background, status bar and navigation bar are `#FF000000`; system bars are transparent via `enableEdgeToEdge`. |

## What actually talks to hardware

### USB discovery — `core/UsbDetector.kt`

Reads USB descriptors through `UsbManager` instead of parsing `adb devices` output.

Classification order:

1. Interface descriptors — class `0xFF`, subclass `0x42`, protocol `0x01` → ADB; protocol `0x03` → fastboot
2. VID/PID table for MediaTek preloader / BROM / DA stages
3. Product/manufacturer string matching

### ADB — `core/AdbProtocol.kt`

Full ADB-over-USB implementation:

```
header (24 bytes, little endian)
  u32 command | u32 arg0 | u32 arg1 | u32 data_length | u32 data_check | u32 magic
  magic = command xor 0xFFFFFFFF
```

Commands implemented: `CNXN`, `AUTH`, `OPEN`, `OKAY`, `WRTE`, `CLSE`, `STLS` (declined with
version 0).

**Authentication** — RSA-2048 key generated once and stored as PKCS#8 in app storage. The token is
a 20-byte SHA-1 digest, so signing is PKCS#1 v1.5 over the SHA-1 `DigestInfo` prefix (not a fresh
hash of the token). If the signature is rejected, the public key is sent in the `adb` wire format:

```
struct RSAPublicKey { u32 len; u32 n0inv; u8 n[64*4]; u8 rr[64*4]; u32 exponent; }
```
base64-encoded, suffixed with ` shelby@android\0`.

**Streams** — `OPEN` allocates a local id, the device answers `OKAY` with its remote id. Writes keep
a 4-packet window of unacknowledged `WRTE`s. Used for:

- `shell:<cmd>` — plain v1 framing (v2 is deliberately not advertised)
- `sync:` — `SEND`/`DATA`/`DONE` and `RECV`/`DATA`/`DONE` for push and pull
- `reboot:<target>` — system, recovery, bootloader, sideload, fastbootd

### Fastboot — `core/FastbootProtocol.kt`

64-byte NUL-terminated ASCII commands, replies starting with `OKAY` / `FAIL` / `DATA` / `INFO`.
`INFO` replies are informational and loop until a terminal status arrives.

- `getvar:<name>` → value
- `download:<hexlen>` → `DATA<hexlen>`, payload, `OKAY`
- `flash:<partition>` → `OKAY` or `DATA`, payload, `OKAY`
- `erase:<partition>`, `set_active:<a|b>`, `reboot[-bootloader|-recovery|-fastboot]`

Progress is measured in real bytes written, not a timer.

### Firmware analysis — `core/FirmwareAnalyzer.kt`

Port of the Python analyzer: streaming ZIP extraction with traversal guards, `.img`/`.bin`
partition mapping, scatter-file detection, `ro.product.model` / `ro.build.*` harvesting from
build.prop-style metadata, Transsion brand voting, and rejection of SP-Flash-Tool packages
(`MTK_All_In_One_DA`, `MTK_Android_Scatter`, preloader, scatter files).

Sensitive partitions (`preloader`, `bootloader`, `gpt`, `userdata`, `metadata`, `nvram`,
`nvdata`, `protect_f`, `protect_s`) are skipped unless the force switch is on.

## Build

Requires JDK 17 (with `javac`), Android SDK platform 35, build-tools 35.

```bat
cd Shelby_v1.9_Android
build.bat assembleDebug
build.bat assembleRelease
```

`build.bat` pins `JAVA_HOME=C:\tools\jdk17` and `ANDROID_HOME=C:\tools\android-sdk`, then calls
the Gradle 8.14.6 distribution in `C:\tools\gradle`. The project also carries a Gradle wrapper
(`gradlew.bat`) for machines that do not have that distribution installed.

Output:

```
app\build\outputs\apk\debug\app-debug.apk
app\build\outputs\apk\release\app-release.apk
```

### Release signing

`app/build.gradle.kts` reads `keystore.properties` from the project root:

```
storeFile=keystore/shelby-release.jks
storePassword=...
keyAlias=shelby
keyPassword=...
```

When the properties file or the keystore is missing, the release build falls back to the debug
key so a plain checkout still compiles. Both the keystore and the properties file are
git-ignored.

Verify a build:

```bat
verify_apk.bat apk\Shelby_ADB_Tool_v1.1-release.apk
```

Install:

```bat
adb install -r apk\Shelby_ADB_Tool_v1.1-release.apk
```

## Project layout

```
Shelby_v1.9_Android/
├── build.bat
├── settings.gradle.kts
├── build.gradle.kts
├── local.properties
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── mipmap-anydpi-v26/
        │   │   ├── ic_launcher.xml
        │   │   └── ic_launcher_round.xml
        │   ├── mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/
        │   │   ├── ic_launcher_foreground.png
        │   │   ├── ic_launcher.png
        │   │   └── ic_launcher_round.png
        │   ├── drawable/ic_launcher_background.xml
        │   ├── values/{strings,themes}.xml
        │   └── xml/device_filter.xml
        └── java/com/shelby/adb/tool/
            ├── MainActivity.kt
            ├── core/
            │   ├── Config.kt
            │   ├── UsbDeviceModel.kt
            │   ├── UsbDetector.kt
            │   ├── UsbTransport.kt
            │   ├── UsbTransportFactory.kt
            │   ├── AdbKeyManager.kt
            │   ├── AdbProtocol.kt
            │   ├── AdbBackend.kt
            │   ├── FastbootProtocol.kt
            │   ├── FastbootBackend.kt
            │   ├── FirmwareAnalyzer.kt
            │   ├── ImageFormat.kt
            │   └── TerminalPanel.kt
            └── ui/
                ├── Theme.kt
                ├── Components.kt
                ├── TerminalUi.kt
                ├── ShelbyApp.kt
                ├── ShelbyViewModel.kt
                ├── HomeScreen.kt
                ├── DeviceScreens.kt
                └── FlasherScreen.kt
```

## Operational notes

- The first time you connect a device in ADB mode, the target shows **"Allow USB debugging?"**.
  Accept it — that is the RSA key being enrolled.
- USB permission is requested per device per session; Android revokes it on detach.
- Both protocols need the target to actually be in the matching mode. A phone in normal MTP mode
  exposes neither interface and will show as `unknown`.
- `erase` leaves a partition empty until you flash it again.
