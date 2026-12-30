import { execFile } from "node:child_process";
import { randomUUID } from "node:crypto";
import { setTimeout as pause } from "node:timers/promises";
import { promisify } from "node:util";

const exec = promisify(execFile);
const packageName = "dev.studiogram.android";
const launcher = packageName + "/org.telegram.ui.LaunchActivity";
const lab = packageName + "/org.telegram.ui.StudioGramLabActivity";
const botPattern = /^[a-z][a-z0-9_]{1,28}bot$/i;
const appPattern = /^[a-z][a-z0-9_]{2,29}$/i;

export function miniAppLink(bot, app, start = "", allowedBots = "") {
  const name = bot.replace(/^@/, "").toLowerCase();
  const allowed = new Set(allowedBots.split(",").map(value => value.trim().replace(/^@/, "").toLowerCase()).filter(Boolean));
  if (!botPattern.test(name) || name.length > 32 || !allowed.has(name)) throw new Error("Choose a test bot listed in STUDIOGRAM_TEST_BOTS.");
  if (!appPattern.test(app) || !/^[a-zA-Z0-9_-]{0,512}$/.test(start)) throw new Error("Check the Mini App short name and start parameter.");
  return "https://t.me/" + name + "/" + app + (start ? "?startapp=" + start : "");
}

export function connectedDevices(output) {
  return output.split(/\r?\n/).flatMap(line => {
    const row = /^([a-z0-9_.:[\]-]+)\s+(device|offline|unauthorized)(?:\s|$)/i.exec(line);
    return row ? [{ serial: row[1], state: row[2] }] : [];
  });
}

async function adb(args, maxBuffer = 128 * 1024) {
  try {
    const command = process.env.STUDIOGRAM_ADB || "adb";
    return (await exec(command, args, { timeout: 12_000, maxBuffer, windowsHide: true })).stdout;
  } catch {
    throw new Error("ADB did not complete the command. Check the connection and Android platform tools.");
  }
}

export async function deviceList() {
  return connectedDevices(await adb(["devices"]));
}

export async function selectDevice() {
  const preferred = process.env.STUDIOGRAM_DEVICE;
  const online = (await deviceList()).filter(row => row.state === "device");
  const selected = preferred ? online.find(row => row.serial === preferred) : online.length === 1 ? online[0] : undefined;
  if (!selected) throw new Error("Connect an authorized Android device. Set STUDIOGRAM_DEVICE when using multiple devices.");
  return selected.serial;
}

export async function probeInstallation() {
  const serial = await selectDevice();
  const path = await adb(["-s", serial, "shell", "pm", "path", packageName]);
  return { installed: path.trim().startsWith("package:"), serial };
}

async function launch(target, args = []) {
  const { installed, serial } = await probeInstallation();
  if (!installed) throw new Error("Install StudioGram on the selected Android device.");
  const output = await adb(["-s", serial, "shell", "am", "start", "-W", "-n", target, ...args]);
  if (/\b(?:Error|Exception)\b/i.test(output) || !/Status:\s*ok/i.test(output)) {
    throw new Error("Android could not open StudioGram on the selected device.");
  }
  return { started: true, serial };
}

export const openLab = () => launch(lab);

export async function dispatchMiniApp({ bot, app, start }) {
  const url = miniAppLink(bot, app, start, process.env.STUDIOGRAM_TEST_BOTS);
  const result = await launch(launcher, ["-a", "android.intent.action.VIEW", "-d", url]);
  return { ...result, bot: bot.toLowerCase(), app };
}


export function miniAppHasMarker(xml, marker) {
  // Only inspect text and content descriptions authored in a StudioGram WebView.
  // Never send the UI dump or other visible strings to the MCP client.
  const unescapeXml = value => value.replace(/&(?:amp|lt|gt|quot|apos);/g, code =>
    ({ "&amp;": "&", "&lt;": "<", "&gt;": ">", "&quot;": '"', "&apos;": "'" })[code]);
  const stack = [];
  for (const tag of xml.matchAll(/<node\b[^>]*>|<\/node>/g)) {
    const node = tag[0];
    if (node === "</node>") {
      stack.pop();
      continue;
    }
    const attr = name => new RegExp('(?:^|\\s)' + name + '="([^"]*)"').exec(node)?.[1] ?? "";
    const webView = Boolean(stack.at(-1)) || attr("class") === "android.webkit.WebView" && attr("package") === packageName;
    if (webView && attr("package") === packageName && [attr("text"), attr("content-desc")].some(value => unescapeXml(value) === marker)) {
      return true;
    }
    if (!node.endsWith("/>")) stack.push(webView);
  }
  return false;
}

export async function verifyMiniApp(input) {
  if (!/^[\p{L}\p{N} .:_-]{2,80}$/u.test(input.marker)) throw new Error("Use a short accessibility marker from the test Mini App.");
  const { serial, bot, app } = await dispatchMiniApp(input);
  const remote = "/data/local/tmp/studiogram-miniapp-" + randomUUID() + ".xml";
  try {
    for (let attempt = 0; attempt < 4; attempt++) {
      const tasks = await adb(["-s", serial, "shell", "dumpsys", "activity", "activities"]);
      const foreground = tasks.split(/\r?\n/).find(line => /(?:topResumedActivity|mResumedActivity)/.test(line));
      if (!foreground?.includes(packageName + "/org.telegram.ui.LaunchActivity")) break;
      await adb(["-s", serial, "shell", "uiautomator", "dump", remote]);
      const xml = await adb(["-s", serial, "exec-out", "cat", remote], 512 * 1024);
      if (miniAppHasMarker(xml, input.marker)) return { verified: true, bot, app };
      if (attempt < 3) await pause(1200);
    }
    return { verified: false, bot, app, reason: "The test marker did not appear in the StudioGram WebView." };
  } finally {
    await adb(["-s", serial, "shell", "rm", "-f", remote]).catch(() => undefined);
  }
}
