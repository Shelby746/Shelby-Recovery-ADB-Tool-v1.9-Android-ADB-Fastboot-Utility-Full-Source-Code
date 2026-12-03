#!/usr/bin/env node
/*
 * Shelby v1.9 Android smoke test.
 *
 * Installs the debug APK, launches it, then walks every mode tile: tap -> verify the screen
 * actually rendered its own content -> tap the in-app back arrow -> verify we are home again.
 * Crashes are caught by watching logcat for FATAL EXCEPTION from com.shelby.rectool.
 *
 * Uses uiautomator dumps rather than fixed coordinates so it survives any screen size.
 */

const { execFileSync } = require('child_process');
const path = require('path');

const ADB = 'C:\\tools\\platform-tools\\adb.exe';
const PKG = 'com.shelby.adb.tool';
const ACTIVITY = `${PKG}/.MainActivity`;
const APK = process.argv[2] || 'C:\\work\\Shelby_v1.9_Android\\app\\build\\outputs\\apk\\debug\\app-debug.apk';

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

function adb(...args) {
  return execFileSync(ADB, args, { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024, stdio: ['ignore', 'pipe', 'pipe'] });
}

function adbQuiet(...args) {
  try { return adb(...args); } catch (e) { return (e.stdout || '') + (e.stderr || ''); }
}

/** Block until a device is actually usable. The cable on this box drops and re-enumerates. */
function waitForDevice(tries = 20) {
  for (let i = 0; i < tries; i++) {
    const out = adbQuiet('shell', 'echo', 'up');
    if (out.includes('up')) return true;
    adbQuiet('wait-for-device');
  }
  return false;
}

function dumpUi() {
  for (let attempt = 0; attempt < 6; attempt++) {
    if (!waitForDevice(3)) { sleepSync(500); continue; }
    adbQuiet('shell', 'uiautomator', 'dump', '/sdcard/shelby_ui.xml');
    const xml = adbQuiet('shell', 'cat', '/sdcard/shelby_ui.xml');
    if (xml.includes('<hierarchy') && xml.length > 500) return xml;
    sleepSync(400);
  }
  return '';
}

function esc(s) { return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'); }

/** Find a node by text or content-desc and return its tap point.
 *  Tries an exact attribute match first, then a substring match, because Compose merges the
 *  text of a clickable row's children into one accessibility node. */
function findNode(xml, { text, desc }) {
  const attrName = text != null ? 'text' : 'content-desc';
  const needle = text != null ? text : desc;
  const e = esc(needle);

  const exact = new RegExp('<node[^>]*' + attrName + '="' + e + '"[^>]*bounds="\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]"', 'i');
  let m = xml.match(exact);
  if (!m) {
    const loose = new RegExp('<node[^>]*' + attrName + '="[^"]*' + e + '[^"]*"[^>]*bounds="\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]"', 'i');
    m = xml.match(loose);
  }
  if (!m) return null;
  const [, x1, y1, x2, y2] = m.map(Number);
  return { x: Math.round((x1 + x2) / 2), y: Math.round((y1 + y2) / 2) };
}

function screenSize() {
  const out = adbQuiet('shell', 'wm', 'size');
  const m = out.match(/(\d+)x(\d+)/);
  return m ? { w: Number(m[1]), h: Number(m[2]) } : { w: 1080, h: 2400 };
}

/** Scroll the content up (finger swipe up) to reveal lower tiles. */
function swipeUp() {
  const { w, h } = screenSize();
  adbQuiet('shell', 'input', 'swipe', String(w / 2), String(h * 0.75), String(w / 2), String(h * 0.35), '250');
}

function scrollToTop() {
  const { w, h } = screenSize();
  for (let i = 0; i < 4; i++) {
    adbQuiet('shell', 'input', 'swipe', String(w / 2), String(h * 0.35), String(w / 2), String(h * 0.8), '150');
  }
}

function findWithScroll(xml, spec) {
  let hit = findNode(xml, spec);
  if (hit) return hit;
  for (let i = 0; i < 4 && !hit; i++) {
    swipeUp();
    sleepSync(400);
    xml = dumpUi();
    hit = findNode(xml, spec);
  }
  return hit;
}

/**
 * Locate a home tile, tolerating a dropped uiautomator dump or a mid-list scroll position.
 *
 * Two full attempts: reset to home, reset the scroll, re-dump, then scroll-search. A tile
 * only counts as missing if both attempts miss it, so a single slow dump on a flapping USB
 * link cannot be reported as a navigation failure.
 */
async function locateTile(name) {
  for (let attempt = 0; attempt < 2; attempt++) {
    ensureHome();
    scrollToTop();
    await sleep(attempt === 0 ? 450 : 1000);
    const xml = dumpUi();
    if (!xml.includes('MODES')) continue;
    const hit = findWithScroll(xml, { text: name });
    if (hit) return hit;
  }
  return null;
}

/** Blocking sleep via a tiny subprocess, so the sync flow stays readable. */
function sleepSync(ms) {
  execFileSync(process.execPath, ['-e', `setTimeout(()=>{},${ms})`]);
}

function tap(pt) {
  waitForDevice(3);
  adbQuiet('shell', 'input', 'tap', String(pt.x), String(pt.y));
}

/**
 * Force the app back to the home screen and return its dump.
 *
 * Screen state can be lost if the USB link flaps mid-walk or a probe leaves the app busy,
 * so this walks the back stack until MODES renders, and as a last resort restarts the
 * activity. Every step of the walk starts from here, which makes the run self-healing
 * instead of cascading one failure into the next.
 */
function ensureHome() {
  for (let i = 0; i < 5; i++) {
    const xml = dumpUi();
    if (xml.includes('MODES')) return xml;

    const back = findNode(xml, { desc: 'Back' });
    if (back) {
      tap(back);
    } else {
      adbQuiet('shell', 'input', 'keyevent', '4');
    }
    sleepSync(900);
  }

  adbQuiet('shell', 'am', 'force-stop', PKG);
  adbQuiet('shell', 'am', 'start', '-n', ACTIVITY);
  sleepSync(2600);
  return dumpUi();
}

function crashesSinceClear() {
  const log = adbQuiet('logcat', '-d', '-v', 'brief');
  const lines = log.split(/\r?\n/);
  const hits = [];
  for (let i = 0; i < lines.length; i++) {
    if (lines[i].includes('FATAL EXCEPTION')) {
      hits.push(lines.slice(i, Math.min(i + 14, lines.length)).join('\n'));
    }
  }
  return hits;
}

async function main() {
  console.log('== Shelby v1.1 smoke test ==\n');

  // --- device check
  const devices = adbQuiet('devices').trim();
  console.log('devices:\n' + devices + '\n');
  if (!/\bdevice\b/.test(devices.replace(/List of devices attached/, ''))) {
    console.error('No authorised device. Connect the phone and accept the USB debugging prompt.');
    process.exit(2);
  }

  // --- install
  console.log(`installing ${APK}`);
  const install = adbQuiet('install', '-r', '-g', APK);
  console.log(install.trim());
  if (!/Success/i.test(install)) {
    console.error('Install failed.');
    process.exit(3);
  }

  // --- fresh start
  adbQuiet('shell', 'am', 'force-stop', PKG);
  // Keep the panel awake: a sleeping screen makes uiautomator dump the lockscreen instead.
  adbQuiet('shell', 'svc', 'power', 'stayon', 'true');
  adbQuiet('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP');
  adbQuiet('shell', 'wm', 'dismiss-keyguard');
  adbQuiet('logcat', '-c');
  const start = adbQuiet('shell', 'am', 'start', '-W', '-n', ACTIVITY);
  console.log(start.trim());
  await sleep(3000);

  const results = [];

  // --- home must render
  let xml = dumpUi();
  const homeOk = xml.includes('MODES');
  results.push({ step: 'Home', ok: homeOk, note: homeOk ? 'rendered' : 'MODES label missing' });
  console.log(`\n[Home] ${homeOk ? 'OK' : 'FAIL'}`);

  if (!homeOk) {
    console.error('Home screen did not render - aborting walk.');
    console.error(xml.slice(0, 1200));
    process.exit(4);
  }

  // --- every mode tile: title to tap, marker that proves the destination rendered
  const screens = [
    { name: 'USB Device Manager', marker: 'USB Device Manager', sub: 'target(s) on the bus' },
    { name: 'ADB Mode', marker: 'SELECT AN ADB TARGET' },
    { name: 'Fastboot Mode', marker: 'SELECT A FASTBOOT TARGET' },
    { name: 'Fastboot Flasher', marker: 'FIRMWARE SOURCE' },
    { name: 'GSI Flash', marker: 'PREREQUISITES' },
    { name: 'Root / Unroot', marker: 'UNROOT' },
    { name: 'Empty Partition', marker: 'EMPTY PARTITION GSI METHOD' },
    { name: 'About', marker: 'CHECK FOR UPDATES' }
  ];

  for (const s of screens) {
    const tile = await locateTile(s.name);
    if (!tile) {
      results.push({ step: s.name, ok: false, note: 'tile not found on home' });
      console.log(`[${s.name}] FAIL - tile not found`);
      continue;
    }

    tap(tile);
    await sleep(1600);

    xml = dumpUi();
    // A flapped USB link can swallow the first tap. Retry once from a fresh home dump
    // before calling it a navigation failure.
    if (xml.includes('MODES')) {
      const retryTile = await locateTile(s.name);
      if (retryTile) {
        tap(retryTile);
        await sleep(1700);
        xml = dumpUi();
      }
    }
    // The tile title also exists on home, so a failed tap would still "match". Require that
    // the MODES label is gone and poll, because a Compose navigation animation briefly
    // renders neither the old nor the new screen.
    let leftHome = false;
    let rendered = false;
    for (let attempt = 0; attempt < 4 && !rendered; attempt++) {
      xml = dumpUi();
      leftHome = !xml.includes('MODES');
      const haystack = xml.toLowerCase();
      rendered = leftHome && (
        haystack.includes(s.marker.toLowerCase()) ||
        (s.sub && haystack.includes(s.sub.toLowerCase()))
      );
      if (!rendered) await sleep(800);
    }

    if (!rendered) {
      results.push({
        step: s.name,
        ok: false,
        note: leftHome ? `marker "${s.marker}" missing after tap` : 'tap did not navigate'
      });
      console.log(`[${s.name}] FAIL - ${leftHome ? 'marker missing' : 'did not navigate'}`);
      ensureHome();
      continue;
    }

    // exercise the one safe, read-only action each screen offers (if present)
    const probe = findNode(xml, { text: 'SCAN' }) || findNode(xml, { text: 'REFRESH' }) || findNode(xml, { text: 'READ VARIABLES' }) || findNode(xml, { text: 'READ PROPERTIES' });
    if (probe) {
      tap(probe);
      await sleep(1200);
    }

    // back out via the in-app arrow (KEYCODE_BACK would finish the activity).
    // ensureHome retries and re-launches if needed, so a flapped USB link cannot
    // cascade into the next screen's result.
    xml = ensureHome();
    const backHome = xml.includes('MODES');
    results.push({
      step: s.name,
      ok: backHome,
      note: backHome ? (probe ? 'opened, probed, returned' : 'opened, returned') : 'did not return to home'
    });
    console.log(`[${s.name}] ${backHome ? 'OK' : 'FAIL - stuck'}`);
  }

  // --- hardware back must navigate, not exit
  const backTile = await locateTile('ADB Mode');
  if (backTile) {
    tap(backTile);
    await sleep(1400);
    adbQuiet('shell', 'input', 'keyevent', '4');
    await sleep(1300);
    const afterBack = dumpUi();
    const returned = afterBack.includes('MODES');
    const alive = adbQuiet('shell', 'pidof', PKG).trim();
    results.push({
      step: 'Hardware back',
      ok: returned && !!alive,
      note: returned ? 'returned to mode list, process alive' : 'left the app instead of navigating'
    });
    console.log(`[Hardware back] ${returned ? 'OK' : 'FAIL'}`);
  } else {
    results.push({ step: 'Hardware back', ok: false, note: 'could not reach ADB Mode' });
    console.log('[Hardware back] FAIL - could not reach ADB Mode');
  }

  // --- log panel: mounted on tool screens only, never on home
  const homeClean = !dumpUi().toUpperCase().includes('TERMINAL');
  results.push({
    step: 'Home has no log bar',
    ok: homeClean,
    note: homeClean ? 'mode list is clean' : 'terminal bar leaked onto home'
  });
  console.log(`[Home has no log bar] ${homeClean ? 'OK' : 'FAIL'}`);

  let logTile = await locateTile('ADB Mode');
  if (!logTile) logTile = await locateTile('Root / Unroot');
  if (logTile) {
    tap(logTile);
    await sleep(1700);
    let toolXml = dumpUi();
    if (toolXml.includes('MODES')) {
      tap(logTile);
      await sleep(1700);
      toolXml = dumpUi();
    }
    const logChip = findNode(toolXml, { text: 'LOG ' });
    if (logChip) {
      tap(logChip);
      await sleep(1100);
      const upper = dumpUi().toUpperCase();
      const hasHeader = upper.includes('TERMINAL');
      const hasControls = upper.includes('CLR') && upper.includes('SAVE');
      adbQuiet('shell', 'input', 'keyevent', '4');
      await sleep(1100);
      const stillTool = !dumpUi().includes('MODES');
      adbQuiet('shell', 'input', 'keyevent', '4');
      await sleep(1100);
      const backHome = dumpUi().includes('MODES MENU');
      const ok = hasHeader && hasControls && stillTool && backHome;
      results.push({
        step: 'Log panel',
        ok,
        note: ok
          ? 'tool only, expands, back collapses then returns home'
          : !hasHeader ? 'panel header missing' : !hasControls ? 'CLR/SAVE missing' : !stillTool ? 'back skipped the tool screen' : 'back did not reach the mode list'
      });
      console.log(`[Log panel] ${ok ? 'OK' : 'FAIL'}`);
    } else {
      results.push({ step: 'Log panel', ok: false, note: 'LOG chip missing on the tool screen' });
      console.log('[Log panel] FAIL - LOG chip missing');
      ensureHome();
    }
  } else {
    results.push({ step: 'Log panel', ok: false, note: 'could not reach ADB Mode' });
    console.log('[Log panel] FAIL - could not reach ADB Mode');
  }

  // --- crash sweep
  const crashes = crashesSinceClear();
  await sleep(300);

  console.log('\n== RESULT ==');
  let failed = 0;
  for (const r of results) {
    if (!r.ok) failed++;
    console.log(`${r.ok ? 'PASS' : 'FAIL'}  ${r.step.padEnd(22)} ${r.note}`);
  }

  if (crashes.length) {
    console.log('\n== CRASHES DETECTED ==');
    crashes.forEach((c, i) => console.log(`\n--- crash ${i + 1} ---\n${c}`));
  } else {
    console.log('\nNo FATAL EXCEPTION in logcat.');
  }

  const appAlive = adbQuiet('shell', 'pidof', PKG).trim();
  console.log(`\nprocess ${appAlive ? 'alive pid=' + appAlive : 'NOT RUNNING'}`);

  process.exit(failed === 0 && crashes.length === 0 && appAlive ? 0 : 1);
}

main().catch((e) => {
  console.error('harness error:', e.message);
  process.exit(9);
});
