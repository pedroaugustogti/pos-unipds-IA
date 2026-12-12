import { readdir, readFile } from "node:fs/promises";
import { join } from "node:path";

/**
 * Local data/inbox/*.eml → same shape as KV source (for lab/smoke without CF).
 * @param {string} inboxDir
 */
export function createFsInboxSource(inboxDir) {
  return {
    async listPending() {
      const files = (await readdir(inboxDir))
        .filter((f) => f.endsWith(".eml"))
        .sort();
      const out = [];
      for (const file of files) {
        const raw = await readFile(join(inboxDir, file));
        out.push({
          kvId: `fs:${file}`,
          subject: file,
          slug: file.replace(/\.eml$/, ""),
          raw,
        });
      }
      return out;
    },
  };
}
