import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { z } from "zod";
import { deviceList, dispatchMiniApp, openLab, probeInstallation, verifyMiniApp } from "./adb.mjs";
import { inspectBot } from "./telegram-bot.mjs";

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
}, invoke(deviceList));
server.registerTool("studiogram_installation", {
  description: "Check if the StudioGram Android package is installed on the selected device.",
  annotations: readOnly,
}, invoke(probeInstallation));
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

await server.connect(new StdioServerTransport());
