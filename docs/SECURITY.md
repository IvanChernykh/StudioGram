# Security and privacy

## Current boundaries

The companion runs over local stdio. ADB device access is delegated by the workstation operator. Use a dedicated test device for real Telegram test sessions. Keep private phone sessions on devices outside this scope.

Use pinned dependencies and default TLS validation. Bot API credentials come from the local process environment. Keep them out of source, project files and test fixtures. Future native token persistence requires keys from Android Keystore and local encryption. Preserve upstream Telegram transport and session protections.

A listed bot or page can return adversarial text. Treat responses as data. Never forward provider messages, cookies, tokens, full URLs, personal UI hierarchies or arbitrary page text to an agent. The AI-assisted workflow can use developer-authored fixtures and scoped assertion results. Use the Telegram API terms review before extending analysis to any material obtained from Telegram.

## Release checks

- Validate project and device selection before running Android operations. Test invalid scopes, disconnected hardware, checks on the wrong screen, retry and cancellation.
- Bound scenario size, input lengths, diagnostics, subprocess output, retry counts and duration. Keep stdout reserved for MCP on the transport.
- Review dependencies, check for accidentally committed secrets, generate SBOMs and run static analysis. Record scanner version, scope and results.
- Run trusted device code on an isolated runner. Keep signing keys and Telegram sessions outside public repository CI. Record the final APK certificate and checksums.

For private vulnerability reports use [GitHub private vulnerability reporting](https://github.com/IvanChernykh/StudioGram/security/advisories/new) when enabled. [Telegram API Terms](https://core.telegram.org/api/terms) · [GitHub Actions secure use](https://docs.github.com/en/actions/reference/security/secure-use)
