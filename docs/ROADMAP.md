# Release plan

Estimates are ranges in engineering days for one engineer on this fork. They include implementation, tests and review. Access to an authorized Telegram test account, a developer-owned test bot, and a second supported Android environment determines final acceptance timing.

| Milestone | Deliverable | Estimate |
| --- | --- | --- |
| 1. Audit and foundation | Signed baseline, gap analysis, scope controls, first hosted checks | 2–4 days |
| 2. Developer tools | Native projects and onboarding, fixture, scoped WebView inspector, Bot API diagnostics and local preview | 8–13 days |
| 3. Automation | Declarative runner, MCP 2.0, CLI and reports, reproducible device CI | 6–10 days |
| 4. Professional tools | Limited network diagnostics, simulations, developer-owned fixture workflow | 5–9 days |
| 5. Release | Device and messaging regression, coverage, supply chain and license checks, signed distribution | 5–8 days |

Total estimate is 26–44 engineering days before owner and compliance review wait time. Milestones can overlap. The 1.0 release gate uses the specification's Definition of Done and measured evidence for each mandatory requirement. Commercial pilot goals remain experiments. This release has no cloud service dependency.

## Release evidence

Keep the commit and artifact digests with each build. Record the device, Android version, test command, result, and limits of each check. A successful local APK build and a successful phone smoke test are distinct evidence. Telegram login, messaging regressions and real Mini App execution require an authorized test account.
