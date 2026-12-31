const tokenPattern = /^\d{6,16}:[a-zA-Z0-9_-]{30,100}$/;

function readBotApi(token, request) {
  if (!tokenPattern.test(token ?? "")) throw new Error("Configure the token of your test bot in STUDIOGRAM_BOT_TOKEN.");
  return async method => {
    let reply, body;
    try {
      reply = await request("https://api.telegram.org/bot" + token + "/" + method, {
        method: "POST", redirect: "error", signal: AbortSignal.timeout(8000),
      });
      body = await reply.json();
    } catch {
      throw new Error("Telegram Bot API could not be reached.");
    }
    if (!reply.ok || body?.ok !== true) throw new Error("Telegram Bot API rejected the bot status request.");
    return body.result;
  };
}

function webhookIssue(value) {
  if (typeof value !== "string" || !value) return null;
  if (/timed? out|timeout/i.test(value)) return "timeout";
  if (/\b(?:TLS|SSL|certificate)\b/i.test(value)) return "tls";
  if (/resolve|DNS/i.test(value)) return "dns";
  if (/\bHTTP\b|\b[45]\d{2}\b/i.test(value)) return "http";
  return "other";
}

export async function inspectBot(token, request = fetch) {
  const get = readBotApi(token, request);
  const [bot, webhook] = await Promise.all([get("getMe"), get("getWebhookInfo")]);
  return {
    id: bot.id, username: bot.username, inlineMode: Boolean(bot.supports_inline_queries),
    webhookConfigured: Boolean(webhook.url), pendingUpdates: webhook.pending_update_count,
    lastErrorAt: webhook.last_error_date ?? null,
  };
}

export async function inspectBotConfiguration(token, request = fetch) {
  const get = readBotApi(token, request);
  const [webhook, menu, commands] = await Promise.all([
    get("getWebhookInfo"), get("getChatMenuButton"), get("getMyCommands"),
  ]);
  if (!webhook || !Array.isArray(commands)) throw new Error("Telegram Bot API returned invalid configuration data.");
  const type = ["default", "commands", "web_app"].includes(menu?.type) ? menu.type : "unknown";
  return {
    webhookConfigured: Boolean(webhook.url),
    lastWebhookIssue: webhookIssue(webhook.last_error_message),
    pendingUpdates: Number.isSafeInteger(webhook.pending_update_count) ? webhook.pending_update_count : null,
    menuType: type,
    menuUsesHttps: type === "web_app" ? /^https:\/\//i.test(menu.web_app?.url ?? "") : null,
    commands: commands.slice(0, 100).flatMap(entry =>
      /^[a-z0-9_]{1,32}$/.test(entry?.command ?? "") ? [entry.command] : []),
  };
}
