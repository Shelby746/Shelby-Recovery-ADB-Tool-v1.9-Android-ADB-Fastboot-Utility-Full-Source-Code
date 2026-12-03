# Changelog

All notable changes to Shelby Recovery ADB Tool. Versioning is `major.minor`.

## 1.9 — 2026-11-03

GSI Flash, Root / Unroot and Empty Partition now carry the USB backend themselves.

### Added

- **fastbootd is entered automatically when the sequence needs it.** `system`, `product`,
  `system_ext`, `vendor` and `odm` live inside the super partition on every target built after
  Android 10; the bootloader cannot map them, so writing them there fails with "not enough
  space". If the target reports a `super` partition and the sequence touches a logical
  partition, the app issues `reboot-fastboot`, waits up to 90 s for the interface, re-attaches
  and only then writes. The GSI, Empty Partition and stock-ROM flows all do this, once, before
  the first byte — not per step.
- **The link row tells the truth.** `Fastboot link` now reads `serial · bootloader` or
  `serial · fastbootd`, so it is obvious which stage the target is in when a flash is queued.
- **Clear failure when the target has no fastbootd.** A bootloader that refuses
  `reboot-fastboot` is reported as such and the sequence is not started, instead of dying
  half-way through with a partition error.
- **Self-connecting flash screens.** The GSI, Root / Unroot and Empty Partition screens have
  no device list of their own, so the fastboot link is established on the spot: the bus is
  rescanned, the first target that speaks fastboot is attached, and the sequence runs.
- **Automatic ADB to bootloader hop.** If the phone is only on the ADB link when a flash is
  requested, the app issues `reboot:bootloader`, polls the bus for up to 45 s, then attaches
  and flashes. A phone that was simply plugged in now works from one button.
- **Silent link on screen open.** Opening a flash screen attaches an already-permitted
  fastboot device, so the `Fastboot link` row shows the real serial without a system dialog.

### Changed

- `connectFastboot()` takes the log mode and a completion callback, so the link-up is logged
  under `gsi` / `root` / `empty_partition` rather than the generic `fastboot` channel.
- Version 1.9, version code 190.

## 1.1 — 2026-11-03

First public build of the native Android rewrite.

### Added

- **USB Device Manager** — enumerates every attached USB device, classifies it as ADB,
  fastboot, fastbootd, MTP or unknown, and shows the full USB descriptor.
- **ADB Mode** — real ADB over USB bulk endpoints: RSA-2048 authentication with a persistent
  key, `CNXN`/`AUTH`/`OPEN`/`WRTE`/`OKAY`/`CLSE` multiplexing, shell streams, `sync:`
  push and pull, and reboot to system, recovery, bootloader, sideload or fastbootd.
- **Fastboot Mode** — `getvar`, slot inspection, single-partition flash, erase, `set_active`
  and reboot, with progress measured in real bytes transferred.
- **Fastboot Flasher** — loads a stock ROM ZIP or a single image, analyses the package
  (partition mapping, Transsion detection, scatter/SP-Flash-Tool rejection) and flashes the
  partition set in order.
- **GSI Flash** — one button runs `system` → `boot` → `vbmeta`.
- **Root / Unroot** — one button each. Root writes the patched `vbmeta` then the patched
  `boot`; Unroot writes the stock pair back.
- **Empty Partition** — frees `product` and `system_ext`, then flashes `system`, `boot` and
  `vbmeta`, for targets without spare super partition space.
- **Image slots** — Root, GSI and Empty Partition stage several images at once. Each pick
  sniffs the file magic (boot, vbmeta, sparse, ext4, erofs) and warns when the file cannot
  belong to that slot.
- **CLEAR on every image slot** — `CLEAR` sits beside `SELECT` on every row, dimmed until a
  file is staged. A wrong pick is removed without choosing a replacement, and the cached copy
  is deleted from the working directory.
- **CLEAR ALL on every slot list** — one tap at the bottom of the Root, GSI and Empty
  Partition lists drops every staged image in that list at once, deleting the cached copies.
- **CLEAR on the firmware source** — drops the loaded package and its extracted images.

### Changed

- Rewritten from the Python CLI as a native Kotlin + Jetpack Compose app. The old build
  shelled out to the `adb` and `fastboot` binaries, which cannot work inside an APK sandbox;
  this build speaks both protocols itself.
- New package id `com.shelby.adb.tool`, version code 20.
- App name is now **Shelby Recovery ADB Tool**.
- Home screen: larger wordmark, centred; `MODES` renamed to `MODES MENU`; tiles are
  left-aligned with a chevron; tighter spacing so all eight modes fit one screen.
- Monochrome throughout — pure black AMOLED background, white and grey only. Severity in the
  log is carried by brightness, not colour.
- The log bar sits at the bottom of every tool screen, collapsed to one line. Tapping it opens
  the log list with `CLR` and `SAVE`; hardware back collapses it before leaving the screen.
- Hardware back always returns to the mode list instead of exiting the app.

### Fixed

- Log list now opens on the newest line — the animated scroll was being cancelled on first
  layout and left the panel parked at the top.
- Renamed package no longer leaves the old source tree behind in the build mirror
  (robocopy switched to `/MIR`).
- About page no longer carries the long "what changed" wall of text.

### Known limits

- A target must already be in ADB or fastboot mode; the app cannot force a device into
  bootloader from a cold, non-debuggable state.
- Fastboot flashing needs the matching `android.hardware.usb.host` support on the host phone.
- Sensitive partitions (`preloader`, `bootloader`, `gpt`, `userdata`, `metadata`, `nvram`,
  `nvdata`, `protect_f`, `protect_s`) are skipped unless the force switch is on.
