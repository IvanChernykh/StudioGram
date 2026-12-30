import { execFile } from "node:child_process";
import { promisify } from "node:util";

const exec = promisify(execFile);
const packageName = "dev.devgram.android";
const launcher = packageName + "/org.telegram.ui.LaunchActivity";
const lab = packageName + "/org.telegram.ui.DevgramLabActivity";
const botPattern = /^[a-z][a-z0-9_]{1,28}bot$/i;
const appPattern = /^[a-z][a-z0-9_]{2,29}$/i;

export function miniAppLink(bot, app, start = "", allowedBots = "") {
  const name = bot.replace(/^@/, "").toLowerCase();
  const allowed = new Set(allowedBots.split(",").map(value => value.trim().replace(/^@/, "").toLowerCase()).filter(Boolean));
  if (!botPattern.test(name) || name.length > 32 || !allowed.has(name)) throw new Error("Choose a test bot listed in DEVGRAM_TEST_BOTS.");
  if (!appPattern.test(app) || !/^[a-zA-Z0-9_-]{0,512}$/.test(start)) throw new Error("Check the Mini App short name and start parameter.");
  return "https://t.me/" + name + "/" + app + (start ? "?startapp=" + start : "");
}

export function connectedDevices(output) {
  return output.split(/\r?\n/).flatMap(line => {
    const row = /^([a-z0-9_.:[\]-]+)\s+(device|offline|unauthorized)(?:\s|$)/i.exec(line);
    return row ? [{ serial: row[1], state: row[2] }] : [];
  });
}

async function adb(args) {
  try {
    const command = process.env.DEVGRAM_ADB || "adb";
    return (await exec(command, args, { timeout: 12_000, maxBuffer: 128 * 1024, windowsHide: true })).stdout;
  } catch {
    throw new Error("ADB did not complete the command. Check the connection and Android platform tools.");
  }
}

export async function deviceList() {
  return connectedDevices(await adb(["devices"]));
}

export async function selectDevice() {
  const preferred = process.env.DEVGRAM_DEVICE;
  const online = (await deviceList()).filter(row => row.state === "device");
  const selected = preferred ? online.find(row => row.serial === preferred) : online.length === 1 ? online[0] : undefined;
  if (!selected) throw new Error("Connect an authorized Android device. Set DEVGRAM_DEVICE when using multiple devices.");
  return selected.serial;
}

export async function probeInstallation() {
  const serial = await selectDevice();
  const path = await adb(["-s", serial, "shell", "pm", "path", packageName]);
  return { installed: path.trim().startsWith("package:"), serial };
}

async function launch(target, args = []) {
  const { installed, serial } = await probeInstallation();
  if (!installed) throw new Error("Install Devgram on the selected Android device.");
  const output = await adb(["-s", serial, "shell", "am", "start", "-W", "-n", target, ...args]);
  if (/\b(?:Error|Exception)\b/i.test(output) || !/Status:\s*ok/i.test(output)) {
    throw new Error("Android could not open Devgram on the selected device.");
  }
  return { started: true, serial };
}

export const openLab = () => launch(lab);

export async function dispatchMiniApp({ bot, app, start }) {
  const url = miniAppLink(bot, app, start, process.env.DEVGRAM_TEST_BOTS);
  const result = await launch(launcher, ["-a", "android.intent.action.VIEW", "-d", url]);
  return { ...result, bot: bot.toLowerCase(), app };
}
