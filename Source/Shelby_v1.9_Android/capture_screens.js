#!/usr/bin/env node
/*
 * Shelby v1.1 visual capture.
 *
 * Walks every screen and saves a PNG of each so the layout can be eyeballed after a
 * theme change. Uses text-based tile lookup plus an ensureHome guard, so it does not
 * depend on fixed coordinates or on the previous screen being where we left it.
 *
 * Usage: node capture_screens.js [outDir]
 */

const { execFileSync } = require('child_process');
const path = require('path');
const fs = require('fs');

const os = require('os');

const ADB = 'C:\\tools\\platform-tools\\adb.exe';
const PKG = 'com.shelby.adb.tool';
const ACTIVITY = `${PKG}/.MainActivity`;
const OUT = process.argv[2] || path.join(os.tmpdir(), 'shelby-shots');

const sleepSync = (ms) => execFileSync(process.execPath, ['-e', `setTimeout(()=>{},${ms})`]);
const adb = (...a) => {
  try { return execFileSync(ADB, a, { encoding: 'utf8', maxBuffer: 64e6, stdio: ['ignore', 'pipe', 'pipe'] }); }
  catch (e) { return (e.stdout || '') + (e.stderr || ''); }
};

function waitForDevice(tries = 12) {
  for (let i = 0; i < tries; i++) {
    if (adb('shell', 'echo', 'up').includes('up')) return true;
    adb('wait-for-device');
  }
  return false;
}

function dumpUi() {
  for (let attempt = 0; attempt < 6; attempt++) {
    if (!waitForDevice(3)) { sleepSync(500); continue; }
    adb('shell', 'uiautomator', 'dump', '/sdcard/cap.xml');
    const xml = adb('shell', 'cat', '/sdcard/cap.xml');
    if (xml.includes('<hierarchy') && xml.length > 500) return xml;
    sleepSync(400);
  }
  return '';
}

function findNode(xml, text) {
  const e = text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const re = new RegExp('<node[^>]*text="[^"]*' + e + '[^"]*"[^>]*bounds="\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]"', 'i');
  const m = xml.match(re);
  if (!m) return null;
  return { x: Math.round((+m[1] + +m[3]) / 2), y: Math.round((+m[2] + +m[4]) / 2) };
}

function tap(pt) {
  waitForDevice(3);
  adb('shell', 'input', 'tap', String(pt.x), String(pt.y));
}

function swipeUp() {
  adb('shell', 'input', 'swipe', '540', '1900', '540', '900', '300');
}

function scrollToTop() {
  for (let i = 0; i < 4; i++) {
    adb('shell', 'input', 'swipe', '540', '900', '540', '1900', '150');
  }
}

function ensureHome() {
  for (let i = 0; i < 5; i++) {
    const xml = dumpUi();
    if (xml.includes('MODES')) return xml;
    const back = findNode(xml, 'Back');
    if (back) tap(back); else adb('shell', 'input', 'keyevent', '4');
    sleepSync(900);
  }
  adb('shell', 'am', 'force-stop', PKG);
  adb('shell', 'am', 'start', '-n', ACTIVITY);
  sleepSync(2600);
  return dumpUi();
}

function findWithScroll(xml, text) {
  let hit = findNode(xml, text);
  for (let i = 0; i < 4 && !hit; i++) {
    swipeUp();
    sleepSync(500);
    xml = dumpUi();
    hit = findNode(xml, text);
  }
  return hit;
}

function shoot(name) {
  const remote = `/sdcard/cap_${name}.png`;
  const local = path.join(OUT, `${name}.png`);
  adb('shell', 'screencap', '-p', remote);
  try {
    execFileSync(ADB, ['pull', remote, local], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] });
    return local;
  } catch (e) {
    return null;
  }
}

const SCREENS = [
  ['home', null],
  ['usb', 'USB Device Manager'],
  ['adb', 'ADB Mode'],
  ['fastboot', 'Fastboot Mode'],
  ['flasher', 'Fastboot Flasher'],
  ['gsi', 'GSI Flash'],
  ['root', 'Root / Unroot'],
  ['empty', 'Empty Partition'],
  ['about', 'About']
];

fs.mkdirSync(OUT, { recursive: true });

adb('shell', 'svc', 'power', 'stayon', 'true');
adb('shell', 'input', 'keyevent', 'KEYCODE_WAKEUP');
adb('shell', 'am', 'force-stop', PKG);
adb('shell', 'am', 'start', '-n', ACTIVITY);
sleepSync(2600);

for (const [name, tileText] of SCREENS) {
  let xml = ensureHome();
  scrollToTop();
  sleepSync(400);

  if (tileText) {
    xml = dumpUi();
    const tile = findWithScroll(xml, tileText);
    if (!tile) { console.log(`${name}: tile "${tileText}" not found`); continue; }
    tap(tile);
    sleepSync(1500);
  }

  const file = shoot(name);
  console.log(`${name}: ${file ? 'saved ' + file : 'FAILED'}`);
}

// --- log panel: tool screens only, expanded and collapsed
ensureHome();
scrollToTop();
sleepSync(400);

let xml = dumpUi();
const adbTile = findWithScroll(xml, 'ADB Mode');
if (adbTile) {
  tap(adbTile);
  sleepSync(1600);
  let toolXml = dumpUi();
  if (toolXml.includes('MODES')) {
    tap(adbTile);
    sleepSync(1600);
    toolXml = dumpUi();
  }
  const chip = findNode(toolXml, 'LOG ');
  if (chip) {
    tap(chip);
    sleepSync(1100);
    console.log(`logpanel: ${shoot('logpanel') ? 'saved' : 'FAILED'}`);

    const hide = findNode(dumpUi(), 'HIDE');
    if (hide) {
      tap(hide);
      sleepSync(900);
      console.log(`logpanel-collapsed: ${shoot('logpanel-collapsed') ? 'saved' : 'FAILED'}`);
    }
  } else {
    console.log('logpanel: LOG chip not found on ADB screen');
  }
} else {
  console.log('logpanel: ADB Mode tile not found');
}

console.log('done ->', OUT);
