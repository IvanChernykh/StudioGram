import assert from "node:assert/strict";
import test from "node:test";
import { inspectBotConfiguration } from "./telegram-bot.mjs";

test("bot configuration gives bounded diagnostics without endpoint URLs and descriptions", async () => {
  const configuration = {
    getWebhookInfo: { url: "https://private.example/callback", last_error_message: "HTTP 410 private path", pending_update_count: 7 },
    getChatMenuButton: { type: "web_app", text: "private menu label", web_app: { url: "https://private.example/start" } },
    getMyCommands: [{ command: "start", description: "private text" }, { command: "@invalid" }],
  };
  const fetch = async url => ({ ok: true, json: async () => ({ ok: true, result: configuration[url.split("/").at(-1)] }) });
  const result = await inspectBotConfiguration("123456789:example_test_credential_value_not_real_01", fetch);
  assert.deepEqual(result, { webhookConfigured: true, lastWebhookIssue: "http", pendingUpdates: 7,
    menuType: "web_app", menuUsesHttps: true, commands: ["start"] });
  assert.doesNotMatch(JSON.stringify(result), /private/);
});

test("bot configuration validates missing tokens before making requests", async () => {
  let requested = false;
  await assert.rejects(inspectBotConfiguration("", async () => { requested = true; }), /Configure/);
  assert.equal(requested, false);
});
