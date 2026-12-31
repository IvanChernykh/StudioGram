import { mkdir } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { setTimeout as pause } from "node:timers/promises";
import { controller } from "./controller.mjs";
import { openStore } from "./store.mjs";

const token = process.env.STUDIOGRAM_CONTROL_BOT_TOKEN;
const expected = process.env.STUDIOGRAM_CONTROL_BOT_USERNAME?.replace(/^@/, "");
const state = process.env.STUDIOGRAM_CONTROL_BOT_DB;
const price = process.env.STUDIOGRAM_SUBSCRIPTION_STARS;
const support = process.env.STUDIOGRAM_PAYMENT_SUPPORT_URL;
const stars = price ? Number(price) : 0;
const allowed = new Set(["getMe", "getWebhookInfo", "getUpdates", "setMyCommands", "setMySettings", "sendMessage", "answerPreCheckoutQuery", "createInvoiceLink"]);
const cancel = new AbortController();
process.once("SIGINT", () => cancel.abort());
process.once("SIGTERM", () => cancel.abort());

async function api(method, body = {}, duration = 8000) {
  if (!allowed.has(method)) throw new Error("Unsupported StudioGram bot API method.");
  try {
    const reply = await fetch("https://api.telegram.org/bot" + token + "/" + method, {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify(body),
      redirect: "error",
      signal: AbortSignal.any([cancel.signal, AbortSignal.timeout(duration)]),
    });
    const data = await reply.json();
    if (reply.ok && data?.ok === true) return data.result;
  } catch {
    // Limit error details to the operation name. The request URI contains a credential.
  }
  throw new Error("Telegram Bot API did not complete " + method + ".");
}

let store;
try {
  if (!/^\d{6,16}:[a-zA-Z0-9_-]{30,100}$/.test(token ?? "") ||
      !/^[a-z][a-z0-9_]{3,31}$/i.test(expected ?? "")) throw new Error("Set the StudioGram bot token and expected public username.");
  if (!state) throw new Error("Configure a private file for StudioGram bot state.");
  if (price && (!/^[1-9]\d{0,4}$/.test(price) || stars > 10000 || !support)) throw new Error("Set a valid Stars price and payment support URL.");
  if (support && (new URL(support).protocol !== "https:" || new URL(support).username)) throw new Error("Payment support requires an HTTPS URL without credentials.");

  let identity = await api("getMe");
  if (!identity?.is_bot || identity.username?.toLowerCase() !== expected.toLowerCase()) {
    throw new Error("The token belongs to a different bot.");
  }
  if (process.argv.includes("--enable-management") && !identity.can_manage_bots) {
    await api("setMySettings", { can_manage_bots: true });
    identity = await api("getMe");
    if (!identity.can_manage_bots) throw new Error("Telegram did not enable management for the configured bot.");
  }
  const webhook = await api("getWebhookInfo");
  if (process.argv.includes("--verify")) {
    console.log(JSON.stringify({ username: identity.username, managementEnabled: Boolean(identity.can_manage_bots),
      hasWebhook: Boolean(webhook?.url) }));
  } else {
    if (webhook?.url) throw new Error("This bot already has an active webhook. StudioGram did not change it.");
    const file = resolve(state);
    await mkdir(dirname(file), { recursive: true, mode: 0o700 });
    store = openStore(file);
    await api("setMyCommands", { commands: [
      { command: "start", description: "StudioGram tools" },
      { command: "newbot", description: "Create a managed bot" },
      { command: "bots", description: "View managed bots" },
      { command: "invite", description: "Invite a developer" },
      { command: "team", description: "View your workspace" },
      { command: "subscribe", description: "StudioGram subscription" },
      { command: "paysupport", description: "Payment support" },
    ] });
    const handle = controller(api, store, identity, { stars, support });
    console.log("StudioGram controller is connected as @" + identity.username + ".");
    while (!cancel.signal.aborted) {
      try {
        const batch = await api("getUpdates", { offset: store.offset(), timeout: 20, limit: 25,
          allowed_updates: ["message", "managed_bot", "pre_checkout_query"] }, 28000);
        for (const update of batch) {
          if (!Number.isSafeInteger(update.update_id)) continue;
          await handle(update);
          store.checkpoint(update.update_id + 1);
        }
      } catch {
        if (!cancel.signal.aborted) await pause(1800, undefined, { signal: cancel.signal }).catch(() => undefined);
      }
    }
  }
} catch (error) {
  const clean = new Set(["Set the StudioGram bot token and expected public username.", "Configure a private file for StudioGram bot state.",
    "Set a valid Stars price and payment support URL.", "Payment support requires an HTTPS URL without credentials.",
    "The token belongs to a different bot.", "This bot already has an active webhook. StudioGram did not change it."]);
  console.error(clean.has(error.message) || /^Telegram Bot API did not complete [A-Za-z]+\.$/.test(error.message)
    ? error.message : "The StudioGram bot could not start.");
  process.exitCode = 1;
} finally {
  store?.close();
}
