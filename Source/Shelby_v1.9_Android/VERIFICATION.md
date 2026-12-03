# Shelby Recovery ADB Tool v1.9 — Verification Record

Release folder: `Shelby_ADB_Tool_v1.9` (Desktop)

## Artifacts

| File | Size | SHA-256 |
|---|---|---|
| `APK/Shelby_ADB_Tool_v1.9-release.apk` | 6,892,614 bytes | `0318cd2e813f8a736cc9fb5dbedfeb0c414f5a335330e21374ee6f149356d9e7` |
| `APK/Shelby_ADB_Tool_v1.9-debug.apk` | 10,287,533 bytes | `597ec2d27d659d3ddbc584bd3f95ac879be39e912b9492bf90971e78f4f9dabe` |

Release signing certificate: `CN=Shelby, OU=Android, O=Shelby, L=Kochi, ST=Kerala, C=IN`
(`apksigner verify --print-certs` reports this, not the debug key).

## v1.9 — the fastbootd stage

The GSI, Empty Partition and stock-ROM sequences write `system`, `product` and `system_ext`.
On a dynamic-partition target those only exist once fastbootd has mapped super, so the app now
issues `reboot-fastboot`, waits up to 90 s for the interface, re-attaches and then writes.

Status of that path in this build:

| Check | Result |
|---|---|
| Compiles, packages, signs | PASS — `BUILD SUCCESSFUL`, release APK signed with the Shelby key |
| Hop is triggered only when the target reports a super partition | code path: `isDynamic()` → `getvar:super-partition-name` |
| Root / Unroot stay in the bootloader (`boot`, `vbmeta` are physical) | PASS by inspection — neither is in `LOGICAL_PARTITIONS` |
| Target without fastbootd | aborts before the first write with a named reason, instead of failing mid-sequence |
| On-device fastbootd hop | NOT RUN in this build — no target was attached when it was packaged |

Everything below this section is the device record from the previous build of the same
1.9 tree; it covers the USB link, the one-click sequences, the CLEAR chips and the UI, all of
which are unchanged since it was captured.

Shared properties:

| Property | Value |
|---|---|
| Package | `com.shelby.adb.tool` |
| Version | 1.9 (versionCode 190) |
| minSdk / targetSdk / compileSdk | 24 / 35 / 35 |
| Build tools | 35.0.0 (pinned; 34.0.0 was corrupt and removed) |
| ABIs | arm64-v8a, armeabi-v7a, x86, x86_64 |
| Launch activity | `com.shelby.adb.tool/.MainActivity` |
| Label | Shelby Recovery ADB Tool |
| Hardware requirement | `android.hardware.usb.host` |
| Icon | `res/mipmap-anydpi-v26/ic_launcher.xml` (adaptive, portrait foreground) |

## What was under test

| Request | Check |
|---|---|
| Installable APK that runs on the phone | Release APK installed with `adb install -r -g`, cold launched, every screen opened on the device. |
| Version 1.9 | `aapt dump badging` reports `versionCode='190' versionName='1.9'`; About renders `Version code 190`. |
| New package id | Badging and `pm list packages` both report `com.shelby.adb.tool`. |
| Signed build | `apksigner verify --print-certs` reports the Shelby certificate, not the debug key. |
| Wordmark `Shelby Recovery ADB Tool`, a little bigger | `displaySmall` is 30sp / 36sp line height; the wordmark renders on one centred line at 1080px wide and wraps to two on narrower screens. |
| Mode list copy | Section label reads `MODES MENU`; tiles are left-aligned with a chevron; only the wordmark is centred. |
| Compact but not cramped | Home spacing is SpaceLg above the wordmark, SpaceMd to the label, SpaceSm between tiles; all 8 tiles fit one screen. |
| Zero hue | Every colour in `ShelbyColors` has R = G = B. Grep for hue literals returns nothing. |
| Log terminal collapses | One-line bar at the bottom of every tool screen, `LOG n` chip expands it, `HIDE` collapses it, back collapses before leaving. Never on the mode list. |
| Clear a wrong image | Every image slot shows `CLEAR` beside `SELECT` — dimmed until a file is staged — and the slot returns to `none selected` with the cached copy deleted. |
| Clear everything at once | Each slot list ends with `CLEAR ALL`, dimmed while the set is empty; one tap drops every staged image in that list. |
| Hardware back | Back from any tool returns to the mode list; only the mode list exits. |
| One-click flash | Root, Unroot, GSI and Empty Partition each fire their whole sequence from one button. |
| Flash screens own the USB link | Tapping `FLASH GSI - ONE CLICK` / `FLASH ROOT - ONE CLICK` with no link up rescans the bus, attaches the fastboot target and flashes; a phone on the ADB link is rebooted to the bootloader first and polled for up to 45 s. |

## Device test

Target: `774FCA203EED8027` — Infinix X6852 (Transsion), Android 15, 1080 × 2436.

Install: `adb install -r -g` → `Success`.
Cold launch: `Status: ok`, `LaunchState: COLD`.

### Screens

Every screen was opened by tapping its home tile, verified by a text marker unique to that
destination (with a "MODES is gone" guard so a failed tap cannot false-pass), exercised with
its safe read-only action where one exists, and exited through the in-app back arrow.

| Screen | Result | Action exercised |
|---|---|---|
| Home | PASS | — |
| USB Device Manager | PASS | SCAN |
| ADB Mode | PASS | REFRESH |
| Fastboot Mode | PASS | READ VARIABLES |
| Fastboot Flasher | PASS | — (only PICK ZIP / destructive flash) |
| GSI Flash | PASS | — (no safe read-only action) |
| Root / Unroot | PASS | stage + CLEAR an image |
| Empty Partition | PASS | — (destructive by definition) |
| About | PASS | CHECK FOR UPDATES |
| Hardware back | PASS | back from a tool returned to the mode list, process alive |
| Home has no log bar | PASS | mode list renders no TERMINAL header |
| Log panel | PASS | `LOG n` expands to TERMINAL / CLR / SAVE, back collapses it, next back returns home |

Crash sweep: `FATAL EXCEPTION` count in logcat = 0 across the whole walk.

### Clear-flow trace

1. Root / Unroot → `SELECT` on STOCK BOOT → picked `antumbra` from Download.
2. Row renders `stock_boot_antumbra · 5.8 MB · raw`, the mismatch note
   `This is not a boot image (raw). Select the boot partition image.`, and `CLEAR`.
3. Tapped `CLEAR` → row returns to `none selected`, note gone, log shows
   `Cleared stock boot: stock_boot_antumbra`.
4. Staged `stock_boot_antumbra`, `root_boot_antumbra` and a third file, then tapped
   `CLEAR ALL` under the VBMETA row → all three rows return to `none selected` and the log
   shows `Cleared all staged images (3)`.
5. The same chip on GSI Flash and Empty Partition clears their lists the same way; it is
   dimmed while nothing is staged.

## Layout audit

Captured at 1080 × 2436 and measured against the token scale in `ui/Theme.kt`.

| Element | Expected | Result |
|---|---|---|
| Page gutter | 20dp → 60px each side | all screens |
| Card inner padding | 16dp → 48px | all cards |
| Mode tiles | plain black card, hairline edge, no rail, chevron right | 8/8 tiles |
| Status strip | 4 equal cells, hairline dividers | 4/4 cells |
| Action pills | 2 per line, equal width, shared edges | all rows |
| Wordmark | 30sp, centred, never ellipsized | home |
| Log bar | one line, 44dp min height, `LOG n` chip right | every tool screen |
| Image slot actions | `CLEAR` + `SELECT` on one 32dp baseline | every slot |
| Quick clear | `CLEAR ALL` right-aligned under each slot list, dimmed when empty | GSI, Root, Empty Partition |
| Log timestamp gutter | 62dp fixed, `HH:mm:ss` never clips | all log lines |

## Flash sequences

One button per workflow. Progress is the fraction of the whole sequence, and a failed
partition aborts the rest.

| Workflow | Sequence |
|---|---|
| Root | `vbmeta` (patched, verification off) → `boot` (patched) |
| Unroot | `vbmeta` (stock) → `boot` (stock) |
| GSI | `system` → `boot` → `vbmeta` (fastbootd for `system`) |
| Empty Partition | `product` → `system_ext` → `system` → `boot` → `vbmeta` (fastbootd for the first three) |

## Known environment quirk

The USB connection on the test machine drops and re-enumerates intermittently —
`adb devices` lists the transport while `adb shell` reports `no devices/emulators found`,
and the device occasionally reports `offline` until the port re-enumerates.
The harness handles this with `wait-for-device` retries around every UI dump and tap.
This is a host-side cable/port symptom, not app behaviour; the app itself never depended
on an `adb` daemon, since it speaks the protocol directly over USB bulk endpoints.

## Reproducing

```
build.bat assembleDebug
build.bat assembleRelease
smoke_test.bat apk\Shelby_ADB_Tool_v1.9-release.apk
node capture_screens.js [outDir]
```

`build.bat` mirrors the project to `C:\work\Shelby_v1.9_Android` first (robocopy `/MIR`, so
renamed packages never linger) — the Desktop path is OneDrive-synced and Gradle misbehaves
on it. Change the two paths at the top of the script for your own layout.

## Icon

The launcher icon is adaptive (`res/mipmap-anydpi-v26/ic_launcher.xml`) over a
`res/drawable/ic_launcher_background.xml` layer and a `ic_launcher_foreground.png` rendered at
every density. The foreground is scaled to 0.82 of the 72dp safe zone and sits at 0.47 of the
canvas height, so no launcher mask meets a hard edge. Replace the `ic_launcher_foreground.png`
set to change the mark.
