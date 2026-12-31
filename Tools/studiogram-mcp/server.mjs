import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { z } from "zod";
import { createDemoFixture, deviceList, dispatchMiniApp, openLab, probeInstallation, verifyMiniApp } from "./adb.mjs";
import { inspectBot, inspectBotConfiguration } from "./telegram-bot.mjs";

import { listProjects } from "./projects.mjs";
import { formatReport, runScenario, scenarioSchema } from "./scenario.mjs";

const server = new McpServer({ name: "studiogram", version: "0.1.0" });
const invoke = fn => async args => {
  try {
    const data = await fn(args);
    return { content: [{ type: "text", text: JSON.stringify(data) }] };
  } catch (error) {
    return { isError: true, content: [{ type: "text", text: error.message }] };
  }
};
const readOnly = { readOnlyHint: true, destructiveHint: false };
const launchHints = { readOnlyHint: false, destructiveHint: false, idempotentHint: true, openWorldHint: false };

server.registerTool("studiogram_devices", {
  description: "List authorized, offline and unpaired Android targets visible to the local ADB server.",
  annotations: readOnly,
}, invoke(() => deviceList()));
server.registerTool("studiogram_installation", {
  description: "Check if the StudioGram Android package is installed on the selected device.",
  annotations: readOnly,
}, invoke(() => probeInstallation()));
server.registerTool("studiogram_open_lab", {
  description: "Bring the StudioGram Lab to the foreground on the selected device.",
  annotations: launchHints,
}, invoke(openLab));
const miniAppInput = { bot: z.string().min(5).max(33), app: z.string().min(3).max(30), start: z.string().max(512).optional() };
server.registerTool("studiogram_open_mini_app", {
  description: "Open the direct Mini App link of a configured test bot in StudioGram. Return whether Android accepted the launch.",
  inputSchema: miniAppInput,
  annotations: { ...launchHints, openWorldHint: true },
}, invoke(dispatchMiniApp));
server.registerTool("studiogram_verify_mini_app", {
  description: "Open an allowlisted test Mini App and check for an accessibility marker inside its WebView. No UI contents are returned.",
  inputSchema: { ...miniAppInput, marker: z.string().min(2).max(80) },
  annotations: { ...launchHints, openWorldHint: true },
}, invoke(verifyMiniApp));
server.registerTool("studiogram_bot_status", {
  description: "Read the configured test bot identity and webhook state using STUDIOGRAM_BOT_TOKEN.",
  annotations: { ...readOnly, openWorldHint: true },
}, invoke(() => inspectBot(process.env.STUDIOGRAM_BOT_TOKEN)));


server.registerTool("studiogram_bot_configuration", {
  description: "Read command names, menu type, and redacted webhook health for the configured test bot.",
  annotations: { ...readOnly, openWorldHint: true },
}, invoke(() => inspectBotConfiguration(process.env.STUDIOGRAM_BOT_TOKEN)));

server.registerTool("studiogram_list_projects", {
  description: "List development and staging projects from the configured StudioGram project file.",
  annotations: readOnly,
}, invoke(() => listProjects()));

server.registerTool("studiogram_get_project", {
  description: "Read a specific development or staging project by ID.",
  inputSchema: z.strictObject({ id: z.string().regex(/^[a-f0-9]{24}$/) }),
  annotations: readOnly,
}, invoke(async ({ id }) => {
  const project = (await listProjects()).find(item => item.id === id);
  if (!project) throw new Error("Test project not found.");
  return project;
}));

const reports = new Map();
let fixtureRunning = false;
server.registerTool("studiogram_run_test", {
  description: "Run a bounded scenario against the bundled StudioGram demo fixture.",
  inputSchema: scenarioSchema,
  annotations: launchHints,
}, async (args, { signal }) => {
  if (fixtureRunning) {
    return { isError: true, content: [{ type: "text", text: "A fixture test is already running." }] };
  }
  fixtureRunning = true;
  try {
    const report = await runScenario(args, createDemoFixture(), signal);
    if (reports.size === 20) reports.delete(reports.keys().next().value);
    reports.set(report.id, report);
    return { structuredContent: report, content: [{ type: "text", text: JSON.stringify(report) }] };
  } finally {
    fixtureRunning = false;
  }
});
server.registerTool("studiogram_get_test_result", {
  description: "Read a recent fixture test result from this MCP process.",
  inputSchema: z.strictObject({ id: z.uuid() }),
  annotations: readOnly,
}, ({ id }) => {
  const report = reports.get(id);
  if (!report) return { isError: true, content: [{ type: "text", text: "Test result not found." }] };
  return { structuredContent: report, content: [{ type: "text", text: JSON.stringify(report) }] };
});

server.registerTool("studiogram_export_report", {
  description: "Convert a recent fixture test result to JSON, JUnit XML or HTML.",
  inputSchema: z.strictObject({ id: z.uuid(), format: z.enum(["json", "junit", "html"]) }),
  annotations: readOnly,
}, ({ id, format }) => {
  const report = reports.get(id);
  if (!report) return { isError: true, content: [{ type: "text", text: "Test result not found." }] };
  return { content: [{ type: "text", text: formatReport(report, format) }] };
});

await server.connect(new StdioServerTransport());
