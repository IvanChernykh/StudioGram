# Device testing

Use a dedicated Android device with the StudioGram development build installed. Connect it with Android Platform Tools. Select an explicit `STUDIOGRAM_DEVICE` when ADB lists multiple connections, including duplicate connections to the same phone.

The built-in Demo is a self-contained Android WebView with no Telegram login requirement. Its scenario tests the initial state, an invalid value, a valid value, and the absence of a fixture runtime error. The fixture accepts only two predefined input values and one button action. The case is independent of the phone's Telegram account, bots and chat history.

```sh
cd Tools/studiogram-mcp
npm ci --ignore-scripts
node cli.mjs examples/demo.json json
node cli.mjs examples/demo.json junit
node cli.mjs examples/demo.json html
```

The command returns 0 for PASS, 1 for FAIL, 2 for invalid arguments or scenarios, and 3 for a cancelled run. Test results are written to stdout as JSON, JUnit XML or HTML. The result contains step outcomes and elapsed times. It excludes device UI contents and provider data.

The local MCP server accepts the same scenario through `studiogram_run_test` and keeps up to 20 results for `studiogram_get_test_result` in the running process. Use `studiogram_export_report` to render an existing result in another format. Register `node` as the stdio command and pass the absolute path to `Tools/studiogram-mcp/server.mjs`.

The [device workflow example](examples/device-check.yml) is for a trusted private repository with a dedicated runner. Staging the supported Android app and connecting the isolated device are prerequisites. Use the public workflow for hosted checks without phone access. [GitHub Actions secure use](https://docs.github.com/en/actions/reference/security/secure-use)
