import { open } from "node:fs/promises";
import { createDemoFixture } from "./adb.mjs";
import { formatReport, runScenario } from "./scenario.mjs";

const [path, format = "json", extra] = process.argv.slice(2);
if (!path || extra || !["json", "html", "junit"].includes(format)) {
  console.error("Usage: node cli.mjs SCENARIO.json [json|html|junit]");
  process.exitCode = 2;
} else {
  const cancel = new AbortController();
  const interrupt = () => cancel.abort();
  process.once("SIGINT", interrupt);
  try {
    const handle = await open(path, "r");
    let scenario;
    try {
      const buffer = Buffer.alloc(16385);
      const { bytesRead } = await handle.read(buffer);
      if (bytesRead > 16384) throw new Error("Scenario is too large.");
      scenario = JSON.parse(buffer.toString("utf8", 0, bytesRead));
    } finally {
      await handle.close();
    }
    const report = await runScenario(scenario, createDemoFixture(), cancel.signal);
    console.log(formatReport(report, format));
    process.exitCode = { PASS: 0, FAIL: 1, SKIP: 3 }[report.status];
  } catch {
    console.error("Unable to read or validate the scenario.");
    process.exitCode = 2;
  } finally {
    process.off("SIGINT", interrupt);
  }
}
