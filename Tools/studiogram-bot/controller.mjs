const usernamePattern = /^[a-z][a-z0-9_]{3,31}$/i;
const managedUsernamePattern = /^[a-z][a-z0-9_]{1,28}bot$/i;
const command = /^\/([a-z]+)(?:@([a-z0-9_]+))?(?:\s+([a-zA-Z0-9_-]{1,64}))?$/i;

function button(text, url) {
  return { inline_keyboard: [[{ text, url }]] };
}

export function controller(api, store, identity, settings, clock = Date.now) {
  const send = (chat, text, reply_markup) => api("sendMessage", { chat_id: chat, text, ...(reply_markup ? { reply_markup } : {}) });
  const replyToMessage = async (message) => {
    const user = message.from;
    if (!user || user.is_bot || message.chat?.type !== "private" || message.chat.id !== user.id) return;
    if (message.successful_payment) {
      const paid = message.successful_payment;
      if (paid.currency === "XTR" && typeof paid.telegram_payment_charge_id === "string" &&
          store.payment(paid.invoice_payload, user.id, paid.total_amount, paid.telegram_payment_charge_id,
            paid.subscription_expiration_date, clock(), paid.is_recurring && !paid.is_first_recurring)) {
        await send(user.id, "StudioGram subscription activated.");
      }
      return;
    }
    const help = /^\/paymenthelp(?:@([a-z0-9_]+))?\s+(\S[^\r\n]{2,319})$/i.exec(message.text ?? "");
    if (help && (!help[1] || help[1].toLowerCase() === identity.username.toLowerCase())) {
      const body = help[2].replace(/\b\d{6,16}:[A-Za-z0-9_-]{30,100}\b/g, "[redacted]");
      const ticket = store.issue(user.id, body, clock());
      await send(user.id, ticket ? "Payment support request #" + ticket + " received."
        : "You already have several recent requests. Please wait for payment support to respond.");
      return;
    }
    const match = command.exec(message.text ?? "");
    if (!match || (match[2] && match[2].toLowerCase() !== identity.username.toLowerCase())) return;
    const [, action, , argument] = match;
    switch (action.toLowerCase()) {
      case "start":
        if (argument?.startsWith("join_")) {
          await send(user.id, store.accept(argument.slice(5), user.id, clock())
            ? "You joined the StudioGram workspace." : "This invitation is unavailable. Ask the workspace owner for a new link.");
          return;
        }
        await send(user.id, "StudioGram\n\n/newbot — Create a managed bot\n/bots — Your managed bots\n/invite — Invite a developer\n/team — Workspace membership\n/subscribe — StudioGram subscription\n/paysupport — Payment support");
        return;
      case "newbot": {
        if (!identity.can_manage_bots) {
          await send(user.id, "Bot creation becomes available when the owner enables Bot Management Mode in BotFather.");
          return;
        }
        const suggested = argument && managedUsernamePattern.test(argument) && argument.length <= 32
          ? argument : "StudioDev" + String(user.id).slice(-6) + "Bot";
        const url = new URL("https://t.me/newbot/" + identity.username + "/" + suggested);
        url.searchParams.set("name", "StudioGram Dev Bot");
        await send(user.id, "Confirm the bot name and username in Telegram.", button("Create bot", url.toString()));
        return;
      }
      case "bots": {
        const bots = store.bots(user.id);
        await send(user.id, bots.length ? bots.map(name => "@" + name).join("\n") : "No managed bots yet. Use /newbot to create one.");
        return;
      }
      case "invite": {
        const invite = store.invite(user.id, clock());
        await send(user.id, invite ? "Share this 24-hour invitation with your developer. It can be accepted once.\n\nhttps://t.me/" +
          identity.username + "?start=join_" + invite : "Your workspace or active invitations reached its limit.");
        return;
      }
      case "team":
        await send(user.id, "Developers in your workspace: " + store.members(user.id) + " of " + store.capacity(user.id, clock()));
        return;
      case "subscribe": {
        if (store.expires(user.id) > clock()) {
          await send(user.id, "StudioGram access through " + new Date(store.expires(user.id)).toISOString().slice(0, 10) + ".");
          return;
        }
        if (!settings.stars) {
          await send(user.id, "Paid subscriptions are currently unavailable.");
          return;
        }
        const payload = store.newInvoice(user.id, settings.stars, clock());
        if (!payload) { await send(user.id, "A subscription payment is already in progress."); return; }
        const url = await api("createInvoiceLink", { title: "StudioGram Pro", description: "30 days of StudioGram Pro with up to 25 invited developers in your workspace",
          payload, currency: "XTR", prices: [{ label: "StudioGram Pro for 30 days", amount: settings.stars }], subscription_period: 2592000 });
        if (typeof url !== "string" || !/^https:\/\/t\.me\//.test(url)) throw new Error("Invalid Telegram invoice URL.");
        await send(user.id, settings.stars + " Stars every 30 days. Telegram shows the price and confirms your payment.",
          button("Subscribe", url));
        return;
      }
      case "paysupport":
        if (settings.support) await send(user.id, "Payment support", button("Get help", settings.support));
        else await send(user.id, "Send /paymenthelp followed by a short description of the issue. Keep passwords and tokens out of the message.");
    }
  };

  return async update => {
    if (update.pre_checkout_query) {
      const check = update.pre_checkout_query;
      const accepted = Boolean(settings.stars && check.total_amount === settings.stars && check.currency === "XTR"
        && store.checkout(check.invoice_payload, check.from?.id, check.total_amount, clock()));
      await api("answerPreCheckoutQuery", { pre_checkout_query_id: check.id, ok: accepted,
        ...(accepted ? {} : { error_message: "This invoice has expired or belongs to a different account. Open /subscribe again." }) });
    } else if (update.managed_bot) {
      const { user, bot } = update.managed_bot;
      if (bot?.is_bot && user && !user.is_bot && Number.isSafeInteger(user.id) && Number.isSafeInteger(bot.id)
          && usernamePattern.test(bot.username ?? "")) store.addBot(bot.id, user.id, bot.username);
    } else if (update.message) await replyToMessage(update.message);
  };
}
