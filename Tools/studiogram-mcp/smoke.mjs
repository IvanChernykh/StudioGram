import assert from "node:assert/strict";
import { execFile } from "node:child_process";
import { randomUUID } from "node:crypto";
import { promisify } from "node:util";
import { openLab } from "./adb.mjs";

const exec = promisify(execFile);
const { serial } = await openLab();
const path = "/data/local/tmp/studiogram-lab-" + randomUUID() + ".xml";
const adb = async args => (await exec(process.env.STUDIOGRAM_ADB || "adb", ["-s", serial, ...args], {
  timeout: 15_000, maxBuffer: 512 * 1024, windowsHide: true,
})).stdout;

async function checkForeground() {
  const activities = await adb(["shell", "dumpsys", "activity", "activities"]);
  const active = activities.split(/\r?\n/).find(line => /(?:topResumedActivity|mResumedActivity)/.test(line));
  assert(active?.includes("dev.studiogram.android/org.telegram.ui.StudioGramLabActivity"), "StudioGram Lab must be foregrounded");
}

try {
  await checkForeground();
  await adb(["shell", "uiautomator", "dump", path]);
  await checkForeground();
  const ui = await adb(["exec-out", "cat", path]);
  assert.match(ui, /package="dev\.studiogram\.android"/);
  assert.match(ui, /(?:Mini Apps|Мини-приложения)/);
  assert.match(ui, /BotFather/);
  assert.match(ui, /MCP/);
  console.log("StudioGram Lab foreground and developer shortcuts verified.");
} finally {
  await adb(["shell", "rm", "-f", path]).catch(() => undefined);
}
