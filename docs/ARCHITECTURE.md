# Architecture

The Android app is a fork of Telegram Android. `TMessagesProj` contains the messaging client, the Telegram WebView integration and native modules. `TMessagesProj_AppStandalone` packages StudioGram. The StudioGram settings row opens a dedicated Activity. Keep additions within the Lab and small, separately reviewable upstream integration points.

| Component | Responsibility |
| --- | --- |
| Android Lab | Project selection, manual launch, saved environment, developer-facing diagnostics and fixture |
| Telegram client | Session ownership and real Mini App launch through the existing Telegram protocol and WebView |
| Local MCP and CLI | Preconfigured device and project selection, validated test steps, assertions, local report output |
| Diagnostics | Explicit session scope, event types, timing and bounded export |
| CI | Hosted unit checks. Device tests run on a trusted isolated runner |
| Future services | Independent scheduling, reporting and collaboration services, subject to licensing and product review |

## Trust boundaries

The Android account and signed Telegram launch data stay in the client. ADB is a privileged local interface. The companion provides selected capabilities and takes its scope from local configuration supplied by the operator. Test projects identify a bot and Mini App explicitly. Only app-owned fixtures can expose arbitrary scripted UI operations or screenshots until the real Mini App binding is independently verified.

Treat WebView pages and their output as untrusted. Prefer typed event names and timings to arbitrary text. Reports should remain usable locally and contain no message content, authorization data, arbitrary WebView contents, cookies, or provider request bodies.

Production users install the signed standalone APK. Node and Android Platform Tools run on a developer workstation. StudioGram 1.0 does not require a cloud server or paid infrastructure.
