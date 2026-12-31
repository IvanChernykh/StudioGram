import { randomUUID } from "node:crypto";
import { z } from "zod";

export const markers = ["Fixture ready", "Fixture passed", "Fixture rejected"];
const operation = z.discriminatedUnion("action", [
  z.strictObject({ action: z.literal("expectText"), text: z.enum(markers), retry: z.number().int().min(0).max(3).default(1) }),
  z.strictObject({ action: z.literal("enter"), value: z.enum(["sample", "invalid"]) }),
  z.strictObject({ action: z.literal("tap"), target: z.literal("check") }),
  z.strictObject({ action: z.literal("noErrors") }),
]);
export const scenarioSchema = z.strictObject({
  version: z.literal(1),
  fixture: z.literal("demo"),
  id: z.string().regex(/^[a-z][a-z0-9_-]{1,39}$/),
  timeoutMs: z.number().int().min(5000).max(60000).default(35000),
  steps: z.array(operation).min(1).max(12),
});

export async function runScenario(input, fixture, cancel) {
  const scenario = scenarioSchema.parse(input);
  const started = Date.now();
  const timeout = AbortSignal.timeout(scenario.timeoutMs);
  const signal = cancel ? AbortSignal.any([cancel, timeout]) : timeout;
  const report = { id: randomUUID(), scenario: scenario.id, fixture: scenario.fixture, status: "PASS", durationMs: 0, steps: [] };
  try {
    signal.throwIfAborted();
    await fixture.open(signal);
    for (const [index, step] of scenario.steps.entries()) {
      signal.throwIfAborted();
      const stepStarted = Date.now();
      let passed = true;
      if (step.action === "expectText") passed = await fixture.expectText(step.text, step.retry, signal);
      if (step.action === "enter") await fixture.enter(step.value, signal);
      if (step.action === "tap") await fixture.tap(signal);
      if (step.action === "noErrors") passed = await fixture.noErrors(signal);
      report.steps.push({ index: index + 1, action: step.action, status: passed ? "PASS" : "FAIL", durationMs: Date.now() - stepStarted });
      if (!passed) {
        report.status = "FAIL";
        report.reason = "assertion_failed";
        break;
      }
    }
  } catch {
    report.status = cancel?.aborted ? "SKIP" : "FAIL";
    report.reason = cancel?.aborted ? "cancelled" : timeout.aborted ? "timeout" : "fixture_unavailable";
  }
  report.durationMs = Date.now() - started;
  return report;
}

function escapeMarkup(value) {
  return String(value).replace(/[&<>"']/g, char => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[char]);
}

export function formatReport(report, format) {
  if (format === "json") return JSON.stringify(report, null, 2);
  const id = escapeMarkup(report.scenario);
  const status = escapeMarkup(report.status);
  const reason = escapeMarkup(report.reason ?? "");
  if (format === "junit") {
    const failure = report.status === "FAIL" ? `<failure message="${reason}"/>` : report.status === "SKIP" ? "<skipped/>" : "";
    return `<?xml version="1.0" encoding="UTF-8"?>\n<testsuite name="StudioGram" tests="1" failures="${Number(report.status === "FAIL")}" skipped="${Number(report.status === "SKIP")}" time="${report.durationMs / 1000}"><testcase name="${id}" time="${report.durationMs / 1000}">${failure}</testcase></testsuite>`;
  }
  if (format === "html") {
    const rows = report.steps.map(step => `<tr><td>${step.index}</td><td>${escapeMarkup(step.action)}</td><td>${escapeMarkup(step.status)}</td><td>${step.durationMs}</td></tr>`).join("");
    return `<!doctype html><html lang="en"><meta charset="utf-8"><title>StudioGram report</title><h1>${id}</h1><p>${status} ${reason} · ${report.durationMs} ms</p><table><thead><tr><th>Step</th><th>Action</th><th>Result</th><th>Time (ms)</th></tr></thead><tbody>${rows}</tbody></table></html>`;
  }
  throw new Error("Unsupported report format.");
}
