import test from "node:test";
import assert from "node:assert/strict";
import { connectedDevices, miniAppHasMarker, miniAppLink } from "./adb.mjs";
import { inspectBot } from "./telegram-bot.mjs";

test("direct links are limited to configured test bots and canonical Telegram URL syntax", () => {
  assert.equal(miniAppLink("@Example_Bot", "TestApp", "a_b-1", " example_bot "), "https://t.me/example_bot/TestApp?startapp=a_b-1");
  assert.equal(miniAppLink("a_bot", "app", "", "a_bot"), "https://t.me/a_bot/app");
  for (const [bot, app, start] of [
    ["ForbiddenBot","TestApp",""], ["Example_Bot","TestApp/x",""], ["Example_Bot","TestApp","a&evil=1"],
    ["Example_Bot;ls","TestApp",""], ["Example_Bot","TestApp","a".repeat(513)],
  ]) assert.throws(() => miniAppLink(bot, app, start, "example_bot"));
});

test("ADB parsing ignores headers and preserves connection states", () => {
  assert.deepEqual(connectedDevices("List of devices attached\r\nR55\tunauthorized\r\n192.0.2.1:41234\tdevice\r\n"), [
    { serial: "R55", state: "unauthorized" }, { serial: "192.0.2.1:41234", state: "device" },
  ]);
});

test("bot status omits webhook endpoint details and never echoes provider errors", async () => {
  const token = "123456:" + "x".repeat(35);
  const request = async url => new Response(JSON.stringify({ ok: true, result: url.endsWith("/getMe")
    ? { id: 8, username: "example_bot", supports_inline_queries: true }
    : { url: "https://example.invalid/private-webhook", pending_update_count: 2, last_error_message: token }
  }), { status: 200 });
  assert.deepEqual(await inspectBot(token, request), {
    id: 8, username: "example_bot", inlineMode: true, webhookConfigured: true, pendingUpdates: 2, lastErrorAt: null,
  });
  await assert.rejects(inspectBot(token, async () => { throw new Error(token); }), /could not be reached/);
  await assert.rejects(inspectBot("invalid", request), /Configure the token/);
});

test("an E2E marker only matches inside the StudioGram WebView", () => {
  const marker = '<node package="dev.studiogram.android" class="android.view.View" content-desc="QA ready"/>';
  assert.equal(miniAppHasMarker(marker, "QA ready"), false);
  assert.equal(miniAppHasMarker('<node class="android.webkit.WebView" package="com.android.chrome">' + marker + '</node>', "QA ready"), false);
  assert.equal(miniAppHasMarker('<node class="android.webkit.WebView" package="dev.studiogram.android">' + marker + '</node>', "QA ready"), true);
  assert.equal(miniAppHasMarker('<node class="android.webkit.WebView" package="dev.studiogram.android"></node>' + marker, "QA ready"), false);
});
