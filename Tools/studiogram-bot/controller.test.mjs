import assert from "node:assert/strict";
import test from "node:test";
import { controller } from "./controller.mjs";
import { openStore } from "./store.mjs";

const now = 1_800_000_000_000;
const identity = { username: "StudioGramControlBot", can_manage_bots: true };
const message = (id, text) => ({ message: { from: { id }, chat: { id, type: "private" }, text } });

function setup(t, config = {}, who = identity) {
  const store = openStore(":memory:");
  t.after(() => store.close());
  const calls = [];
  const api = async (method, body) => {
    calls.push({ method, body });
    if (method === "createInvoiceLink") return "https://t.me/$synthetic";
  };
  return { store, calls, handle: controller(api, store, who, config, () => now) };
}

test("managed bot creation uses Telegram confirmation and lists only owned bots", async t => {
  const { handle, calls } = setup(t);
  await handle(message(123, "/newbot ExampleQABot"));
  const link = calls[0].body.reply_markup.inline_keyboard[0][0].url;
  assert.equal(new URL(link).pathname, "/newbot/StudioGramControlBot/ExampleQABot");
  await handle({ managed_bot: { user: { id: 123 }, bot: { id: 987, is_bot: true, username: "ExampleQABot" } } });
  await handle(message(123, "/bots"));
  assert.equal(calls.at(-1).body.text, "@ExampleQABot");
  await handle(message(124, "/bots"));
  assert.doesNotMatch(calls.at(-1).body.text, /@ExampleQABot/);
});

test("invitations are single-use, cannot be redeemed by their owner and belong to one workspace", async t => {
  const { handle, calls, store } = setup(t);
  await handle(message(123, "/invite"));
  const payload = new URL(calls.at(-1).body.text.split("\n").at(-1)).searchParams.get("start");
  await handle(message(123, "/start " + payload));
  assert.equal(store.members(123), 0);
  await handle(message(124, "/start " + payload));
  await handle(message(125, "/start " + payload));
  assert.equal(store.members(123), 1);
  assert.match(calls.at(-1).body.text, /unavailable/);
  const old = store.invite(123, now - 86400001);
  assert.equal(store.accept(old, 125, now), false);
});

test("billing is gated, validates payer, and applies confirmed payments exactly once", async t => {
  const disabled = setup(t);
  await disabled.handle(message(123, "/subscribe"));
  assert.equal(disabled.calls.some(call => call.method === "createInvoiceLink"), false);
  assert.equal(disabled.store.expires(123), 0);

  const { handle, calls, store } = setup(t, { stars: 150, support: "https://support.example.invalid" });
  await handle(message(123, "/subscribe"));
  const { payload, currency } = calls.find(call => call.method === "createInvoiceLink").body;
  assert.equal(currency, "XTR");
  const check = (id, amount = 150) => ({ pre_checkout_query: { id: "fixture", from: { id }, total_amount: amount, currency: "XTR", invoice_payload: payload } });
  await handle(check(124));
  assert.equal(calls.at(-1).body.ok, false);
  await handle(check(123, 149));
  assert.equal(calls.at(-1).body.ok, false);
  await handle(check(123));
  assert.equal(calls.at(-1).body.ok, true);
  await handle(check(123));
  assert.equal(calls.at(-1).body.ok, false);
  const paid = { currency: "XTR", invoice_payload: payload, total_amount: 150, telegram_payment_charge_id: "fixture",
    subscription_expiration_date: (now + 30 * 86400000) / 1000, is_first_recurring: true };
  const confirmation = { message: { ...message(123, "").message, successful_payment: paid } };
  await handle(confirmation);
  const size = calls.length;
  await handle(confirmation);
  assert.equal(calls.length, size);
  assert.equal(store.expires(123), paid.subscription_expiration_date * 1000);
  assert.equal(store.capacity(123, now), 25);
  assert.equal(store.capacity(124, now), 5);
  assert.equal(store.expires(124), 0);
});

test("foreign groups and bots do not enter the command path", async t => {
  const { handle, calls } = setup(t, {}, { ...identity, can_manage_bots: false });
  await handle({ message: { from: { id: 123 }, chat: { id: 123, type: "group" }, text: "/start" } });
  await handle(message(123, "/help@OtherBot"));
  assert.equal(calls.length, 0);
  await handle(message(123, "/newbot"));
  assert.match(calls.at(-1).body.text, /Bot Management Mode/);
});

test("the built-in payment support records a private case without forwarding", async t => {
  const { handle, calls } = setup(t, { stars: 499 });
  await handle(message(123, "/paysupport"));
  assert.match(calls.at(-1).body.text, /\/paymenthelp/);
  await handle(message(123, "/paymenthelp My receipt needs review"));
  assert.match(calls.at(-1).body.text, /request #1 received/);
  assert.equal(calls.at(-1).body.chat_id, 123);
});