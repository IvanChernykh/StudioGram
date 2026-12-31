import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { formatReport, runScenario, scenarioSchema } from "./scenario.mjs";

const scenario = JSON.parse(await readFile(new URL("./examples/demo.json", import.meta.url), "utf8"));

function fixture() {
  let text = "Fixture ready";
  let value;
  return {
    async open() {},
    async enter(next) { value = next; },
    async tap() { text = value === "sample" ? "Fixture passed" : "Fixture rejected"; },
    async expectText(expected) { return text === expected; },
    async noErrors() { return true; },
  };
}

test("the demonstration checks both invalid and valid transitions", async () => {
  const report = await runScenario(scenario, fixture());
  assert.equal(report.status, "PASS");
  assert.equal(report.steps.length, 8);
  assert.match(formatReport(report, "junit"), /failures="0"/);
  assert.match(formatReport(report, "html"), /demo-readiness/);
  assert.equal(JSON.parse(formatReport(report, "json")).id, report.id);
});

test("scenarios reject arbitrary actions, values and unknown fields", () => {
  for (const step of [{ action: "tap", target: "arbitrary" }, { action: "enter", value: "private token" }, { action: "noErrors", shell: true }]) {
    assert.equal(scenarioSchema.safeParse({ ...scenario, steps: [step] }).success, false);
  }
  assert.equal(scenarioSchema.safeParse({ ...scenario, fixture: "production" }).success, false);
  assert.equal(scenarioSchema.safeParse({ ...scenario, timeoutMs: 60001 }).success, false);
  assert.equal(scenarioSchema.safeParse({ ...scenario, steps: [{ action: "expectText", text: "private" }] }).success, false);
});

test("reports distinguish failed assertions, cancellations and fixture errors without leaking errors", async () => {
  const failure = await runScenario(scenario, { ...fixture(), async expectText() { return false; } });
  assert.equal(failure.reason, "assertion_failed");
  assert.equal(failure.steps.length, 1);
  const cancelled = new AbortController();
  cancelled.abort();
  const skipped = await runScenario(scenario, fixture(), cancelled.signal);
  assert.equal(skipped.status, "SKIP");
  assert.equal(skipped.reason, "cancelled");
  const unavailable = await runScenario(scenario, { async open() { throw new Error("private provider error"); } });
  assert.equal(unavailable.reason, "fixture_unavailable");
  assert.doesNotMatch(JSON.stringify(unavailable), /private/);
});

test("XML and HTML protect their markup boundaries", () => {
  const report = { scenario: '<unsafe&"', status: "FAIL", reason: "a<b", steps: [], durationMs: 154 };
  for (const format of ["html", "junit"]) {
    assert.match(formatReport(report, format), /&lt;unsafe&amp;&quot;/);
    assert.doesNotMatch(formatReport(report, format), /<unsafe/);
  }
  assert.throws(() => formatReport(report, "unknown"), /Unsupported/);
});
