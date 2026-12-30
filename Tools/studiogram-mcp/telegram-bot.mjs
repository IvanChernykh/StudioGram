const tokenPattern = /^\d{6,16}:[a-zA-Z0-9_-]{30,100}$/;

export async function inspectBot(token, request = fetch) {
  if (!tokenPattern.test(token ?? "")) throw new Error("Configure the token of your test bot in STUDIOGRAM_BOT_TOKEN.");
  async function get(method) {
    let reply, body;
    try {
      reply = await request("https://api.telegram.org/bot" + token + "/" + method, {
        method: "POST", redirect: "error", signal: AbortSignal.timeout(8000),
      });
      body = await reply.json();
    } catch { throw new Error("Telegram Bot API could not be reached."); }
    if (!reply.ok || body?.ok !== true) throw new Error("Telegram Bot API rejected the bot status request.");
    return body.result;
  }
  const [bot, webhook] = await Promise.all([get("getMe"), get("getWebhookInfo")]);
  return {
    id: bot.id, username: bot.username, inlineMode: Boolean(bot.supports_inline_queries),
    webhookConfigured: Boolean(webhook.url), pendingUpdates: webhook.pending_update_count,
    lastErrorAt: webhook.last_error_date ?? null,
  };
}
