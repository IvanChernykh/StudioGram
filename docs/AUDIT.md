# Baseline audit

The baseline is `535711b` on public `main`, based on Telegram Android `6121048f`. The audit covers the StudioGram patch, launch and WebView boundaries, standalone build, checked-out submodule revisions, MCP entry points, and distribution inputs. A full third-party code and license audit remains a 1.0 release check.

| Requirement | Baseline evidence | Remaining work |
| --- | --- | --- |
| FR-001 Workspace | Android Lab builds direct links and keeps a draft in memory | Saved projects, environments, favorites, history, import and export |
| FR-002 Mini App Inspector | The upstream client owns the WebView, lifecycle and Telegram bridge | Explicitly selected inspection sessions, minimal event collection and diagnostics export |
| FR-003 Bot Manager | Native BotFather command drafts and a read-only Bot API probe | Saved test bots, menu and command checks, webhook health and permission UX |
| FR-004 Network Inspector | Android WebView reports resource errors | Scoped, redacted errors and metadata with explicit unavailable fields |
| FR-005 Simulation | The native client supports real Android configuration changes | A developer-only fixture and controls for supported emulated values |
| FR-006 Test Runner | ADB opens a direct link and checks an expected marker | Bounded scenario runner, fixture assertions, cancellation, history and reports |
| FR-007 MCP | Six stdio tools, bounded ADB subprocesses and a bot allowlist | Narrower per-app and device scopes, cancellation, structured errors, project and report tools |
| FR-008 AI workflow | MCP can return an assertion result | Use developer-authored fixture data. Review restrictions before enabling any data derived from Telegram |
| FR-009 CI | Local Node tests and Android smoke script | Hosted CI, machine-readable runner reports and trusted private device-runner example |
| FR-010 Reports | Smoke output is text | JSON, HTML, and JUnit XML with redacted content and measured timings |
| FR-011 Local development | Telegram direct links | HTTPS preview and diagnostics, tunnel setup documentation |
| FR-012 Onboarding | Android guide links and English README | Built-in demo, first-run steps, documented setup and a timed first test |

## Initial findings

- Signed ARM64 0.1.0 assembled with JDK 21, SDK 36, and NDK r27c. The embedded application ID, label, version, ARM64 ABI, and APK signature were checked. Capture device results separately from package validation.
- Four MCP tests passed. A live stdio check enumerated all six tools, detected the connected test device, and denied an unlisted test bot. The existing generic marker check can read an Android UI hierarchy locally and should be restricted to a dedicated test device and an unambiguous developer-owned fixture before use in automated jobs.
- `verifyMiniApp` checks the foreground activity, but that activity alone does not identify a specific bot WebView. A marker match needs explicit test scope and this limitation matters before adding taps, text entry or screenshots.
- The current bot allowlist covers a username. Production automation also needs an explicit Mini App short name and a device scope. Bot API diagnostics keep credentials in process environment and omit the webhook URL. The current tool still returns Bot API identity fields.
- The fork preserves upstream functionality. Integrated messaging regression, 80% coverage measurement, independent license review, complete SBOM, and 1.0 release acceptance have not been established by the baseline checks.

## References

[Telegram API Terms](https://core.telegram.org/api/terms) · [Telegram Mini Apps](https://core.telegram.org/bots/webapps) · [Telegram Bot API](https://core.telegram.org/bots/api) · [Android WebViewClient](https://developer.android.com/reference/android/webkit/WebViewClient)
