# StudioGram control bot

The StudioGram control bot is a separate Node.js service. It responds in private chats. Its Telegram account is separate from application API credentials and from any test bots.

| Command | Action |
| --- | --- |
| `/newbot` | Opens Telegram's managed bot confirmation |
| `/bots` | Lists bots owned by the requesting user |
| `/invite` | Creates a one-use workspace link valid for 24 hours |
| `/team` | Shows the size of the user's workspace |
| `/subscribe` | Shows the subscription or creates a 30-day Stars checkout when billing is configured |
| `/paysupport` | Opens the configured payment support page |

## Start on Windows

Run the following command and paste the token only into the protected terminal prompt. Use the bot's public username.

```powershell
./Tools/studiogram-bot/start.ps1 -BotUsername YOUR_BOT_USERNAME -StoreToken -Verify
```

The command verifies ownership of the supplied bot token through `getMe` and stores it with Windows DPAPI for the current Windows user. Add `-EnableManagement` when you want to enable Telegram's Bot Management Mode for that bot. Telegram still requires the user to confirm each new bot. Omit `-Verify` to start the service. An existing webhook is preserved and blocks local polling.

## Android shortcut

Build the Android client with `STUDIOGRAM_CONTROL_BOT_USERNAME` set to the verified bot username. StudioGram adds the shortcut immediately before search on the chats toolbar. A build without a bot username opens StudioGram Lab from that same action.

## Payments and state

Enable billing with an approved Stars price and payment support HTTPS URL. The service confirms the payer, Stars amount and invoice, and records the confirmed charge once in SQLite. An active membership or subscription is a local service record. Team services and production entitlement enforcement have a separate release gate.

Use a supported Node version with `node:sqlite`. Keep the SQLite data file in private application storage and back it up before replacing the bot service. The standalone client never contains the Telegram bot token.

[Telegram Managed Bots](https://core.telegram.org/bots/features#managed-bots) · [Telegram Stars for digital goods](https://core.telegram.org/bots/payments-stars)
