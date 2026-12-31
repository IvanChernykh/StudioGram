import assert from "node:assert/strict";
import test from "node:test";
import { parseProjects, projectAllowsApp } from "./projects.mjs";

const development = { title: "Test workshop", environment: "DEVELOPMENT", bot: "@Developer_bot", app: "fixture", favorite: true };
const production = { ...development, environment: "PRODUCTION", app: "live" };

test("workspace imports only non-production targets into the MCP scope", () => {
  const doc = JSON.stringify({ version: 1, projects: [development, production] });
  const result = parseProjects(doc);
  assert.equal(result.length, 1);
  assert.equal(result[0].bot, "developer_bot");
  assert.match(result[0].id, /^[a-f0-9]{24}$/);
  assert.equal(result[0].id, parseProjects(doc)[0].id);
  assert.equal(projectAllowsApp(result, "@Developer_bot", "fixture"), true);
  assert.equal(projectAllowsApp(result, "developer_bot", "live"), false);
  assert.equal(projectAllowsApp(result, "other_bot", "fixture"), false);
});

test("workspace import rejects unknown fields and malformed targets", () => {
  for (const data of [{ ...development, start: "private" }, { ...development, app: "link/path" }, { ...development, bot: "not_an_app" }]) {
    assert.throws(() => parseProjects(JSON.stringify({ version: 1, projects: [data] })));
  }
});
