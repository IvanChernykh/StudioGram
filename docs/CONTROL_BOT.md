# StudioGram control bot

The StudioGram control bot is a separate Node.js service. It responds in private chats. Its Telegram account is separate from application API credentials and from any test bots.

| Command | Action |
| --- | --- |
| `/newbot` | Opens Telegram's managed bot confirmation |
| `/bots` | Lists bots owned by the requesting user |
| `/invite` | Creates a one-use workspace link valid for 24 hours |
| `/team` | Shows the size of the user's workspace |
| `/subscribe` | Shows the subscription or creates a 30-day Stars checkout when billing is configured |
| `/paysupport` | Opens the configured support page or explains how to open a case with `/paymenthelp` |

## Start on Windows

Run the following command and paste the token only into the protected terminal prompt. Use the bot's public username.

```powershell
./Tools/studiogram-bot/start.ps1 -BotUsername YOUR_BOT_USERNAME -StoreToken -Verify
```

The command verifies ownership of the supplied bot token through `getMe` and stores it with Windows DPAPI for the current Windows user. Add `-EnableManagement` when you want to enable Telegram's Bot Management Mode for that bot. Telegram still requires the user to confirm each new bot. Omit `-Verify` to start the service. An existing webhook is preserved and blocks local polling.

## Android shortcut

StudioGram adds two actions to the Chats toolbar. The folder opens the StudioGram tools inside the client. The StudioGram mark immediately before Search opens the control bot. Builds default to `@App_StudioGramBot`. Override `STUDIOGRAM_CONTROL_BOT_USERNAME` to use your own controller or set it to an empty value to hide the bot shortcut.

## Payments and state

Start the service with `-Stars 499` to offer a 30-day subscription. The free workspace supports five invited developers and Pro supports 25 while the subscription is active. The service checks the payer, Stars amount and invoice and records each confirmed charge once in SQLite. Set `-PaymentSupportUrl` to route payment questions to an HTTPS support page. Without it, `/paymenthelp` records a case in the service database.

Use a supported Node version with `node:sqlite`. Keep the SQLite data file in private application storage and back it up before replacing the bot service. The standalone client never contains the Telegram bot token.

[Telegram Managed Bots](https://core.telegram.org/bots/features#managed-bots) · [Telegram Stars for digital goods](https://core.telegram.org/bots/payments-stars)
