# StudioGram

StudioGram is an Android Telegram client for developers who build and test bots and Mini Apps. Use it alongside your regular messenger to launch Mini Apps, manage bots through BotFather, and run repeatable checks on an Android device.

## What you can do

- Open **StudioGram** next to search in Chats to build, copy, or open a direct Mini App link with an optional launch parameter.
- Open a bot by username. BotFather shortcuts for `/mybots`, `/newbot`, and `/myapps` prepare a draft in the official BotFather chat for you to review and send.
- Use the local MCP server to check a connected device, launch an approved test Mini App, verify a visible marker in its WebView, or inspect a test bot's webhook status.

StudioGram is an unofficial fork of [Telegram for Android](https://github.com/TelegramMessenger/Telegram-Android). Telegram accounts and chats use the upstream client implementation. [Telegram API terms](https://core.telegram.org/api/terms).

## Install on Android

Get the APK for your device from [GitHub Releases](https://github.com/IvanChernykh/StudioGram/releases). The ARM64 APK supports `arm64-v8a` devices. StudioGram uses the application ID `dev.studiogram.android` and can be installed alongside Telegram.

## Build from source

Install JDK 21, Android SDK Platform 36, Build Tools 36.0.0, NDK 27.2.12479018, and CMake 3.22.1. Gradle uses the version pinned in the wrapper.

```sh
git clone --recurse-submodules https://github.com/IvanChernykh/StudioGram.git
cd StudioGram
```

For a reproducible release build, check out the release tag and update the submodules to its recorded revisions.

```sh
git checkout v0.1.0
git submodule update --init --recursive
```

Set `ANDROID_HOME` or put `sdk.dir` in your local `local.properties`. To sign in to Telegram with your build, create an app at [my.telegram.org](https://my.telegram.org/apps) and set `STUDIOGRAM_API_ID` and `STUDIOGRAM_API_HASH` in your build environment. Keep app configuration and signing material out of Git.

```sh
./gradlew :TMessagesProj_AppStandalone:assembleAfatStandalone
```

On Windows, run the same task with the Gradle wrapper JAR.

```powershell
java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain :TMessagesProj_AppStandalone:assembleAfatStandalone
```

To sign the APK with your release keystore, set `STUDIOGRAM_SIGNING_FILE` and `STUDIOGRAM_SIGNING_PASSWORD`. Use the key alias `studiogram`. Set `STUDIOGRAM_ANDROID_ABI` to build for a single architecture. Supported values are `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`. To configure Firebase Cloud Messaging, place your own project configuration at `TMessagesProj_AppStandalone/src/standalone/google-services.json`.

## MCP tools

Install Node.js 22 or later and Android Platform Tools. Connect your device over USB or wireless debugging. Set `STUDIOGRAM_DEVICE` to the device serial when multiple devices are connected. Set `STUDIOGRAM_ADB` if `adb` is outside your executable search path.

```sh
cd Tools/studiogram-mcp
npm ci
npm test
npm run smoke
```

The smoke check opens StudioGram Lab on a device with the APK installed. In your MCP client, register `node` as a stdio command and pass the absolute path to `Tools/studiogram-mcp/server.mjs` as its argument.

| Tool | What it checks |
| --- | --- |
| `studiogram_devices` | Android devices and connection states |
| `studiogram_installation` | Whether StudioGram is installed on the selected device |
| `studiogram_open_lab` | Whether Android opens StudioGram Lab |
| `studiogram_open_mini_app` | Whether Android accepts the launch of an approved test Mini App |
| `studiogram_verify_mini_app` | Whether an expected accessible text marker appears in the Mini App WebView |
| `studiogram_bot_status` | The test bot's username, webhook configuration status, and pending update count |

Set `STUDIOGRAM_TEST_BOTS` to a comma-separated list of test bot usernames you control. Sign in to StudioGram before verifying a Telegram Mini App. Add an accessible text marker such as `QA ready` to your test page and pass it to `studiogram_verify_mini_app`.

For Bot API diagnostics, pass the test bot token through the MCP server's environment as `STUDIOGRAM_BOT_TOKEN`. The server calls `getMe` and `getWebhookInfo` and returns status without revealing the token or webhook URL.

A development build can export your workspace as JSON. Set `STUDIOGRAM_PROJECTS_FILE` in the MCP environment to load it and limit app launches to development or staging entries. Exports omit launch parameters. The companion can also inspect test bot command names and menu type without returning labels or URLs.

## Development and testing

See [Device testing](docs/DEVICE_TESTING.md) to try the bundled fixture with a development build. The [release plan](docs/ROADMAP.md) and [baseline audit](docs/AUDIT.md) track progress toward 1.0.

## Control bot

The [StudioGram control bot](docs/CONTROL_BOT.md) provides managed bot creation, team invitations, and optional Stars checkout. Set its public username at build time to connect the chat toolbar shortcut.

## License

StudioGram is distributed under the [GNU General Public License v2.0](LICENSE). Upstream copyright notices and dependency licenses apply.
