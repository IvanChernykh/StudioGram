import { createHash } from "node:crypto";
import { open } from "node:fs/promises";
import { z } from "zod";

export const normalizeBot = bot => bot.replace(/^@/, "").toLowerCase();
const project = z.strictObject({
  title: z.string().regex(/^[\p{L}\p{N} ._-]{1,48}$/u),
  environment: z.enum(["DEVELOPMENT", "STAGING", "PRODUCTION"]),
  bot: z.string().regex(/^@?[a-z][a-z0-9_]{1,28}bot$/i),
  app: z.string().regex(/^[a-z][a-z0-9_]{2,29}$/i),
  favorite: z.boolean(),
});
const file = z.strictObject({ version: z.literal(1), projects: z.array(project).max(50) });

export function parseProjects(contents) {
  const validated = file.parse(JSON.parse(contents));
  return validated.projects.filter(item => item.environment !== "PRODUCTION").map(item => {
    const bot = normalizeBot(item.bot);
    if (bot.length > 32) throw new Error("Invalid bot username.");
    const id = createHash("sha256").update(JSON.stringify([item.environment, item.title, bot, item.app])).digest("hex").slice(0, 24);
    return { ...item, bot, id };
  });
}

export async function listProjects(path = process.env.STUDIOGRAM_PROJECTS_FILE) {
  if (!path) return [];
  try {
    const handle = await open(path, "r");
    try {
      const buffer = Buffer.alloc(65537);
      const { bytesRead } = await handle.read(buffer);
      if (bytesRead > 65536) throw new Error("Project file is too large.");
      return parseProjects(buffer.toString("utf8", 0, bytesRead));
    } finally {
      await handle.close();
    }
  } catch {
    throw new Error("Could not read the StudioGram project file. Export a clean project file in the Lab.");
  }
}

export function projectAllowsApp(projects, bot, app) {
  return projects.some(item => item.bot === normalizeBot(bot) && item.app.toLowerCase() === app.toLowerCase());
}
