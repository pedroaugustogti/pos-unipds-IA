/**
 * EverShop spawns cron/event child node processes without windowsHide.
 * On Windows that opens visible black consoles on every start/restart.
 */
import fs from "node:fs";
import path from "node:path";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const evershopRoot = path.dirname(
  require.resolve("@evershop/evershop/package.json"),
);

const files = [
  "dist/bin/lib/startCronProcess.js",
  "dist/bin/lib/startSubscriberProcess.js",
];

const needle = `spawn('node', `;
let patched = 0;

for (const rel of files) {
  const file = path.join(evershopRoot, rel);
  if (!fs.existsSync(file)) {
    console.warn(`[windows-hide] skip missing ${rel}`);
    continue;
  }
  let src = fs.readFileSync(file, "utf8");
  if (src.includes("windowsHide: true")) {
    console.log(`[windows-hide] already OK ${rel}`);
    continue;
  }
  if (!src.includes(needle)) {
    console.warn(`[windows-hide] spawn pattern not found ${rel}`);
    continue;
  }
  // Insert windowsHide into the options object of spawn('node', args, { ... })
  src = src.replace(
    /spawn\('node',\s*(\w+),\s*\{/g,
    "spawn('node', $1, {\n        windowsHide: true,",
  );
  if (!src.includes("windowsHide: true")) {
    console.warn(`[windows-hide] failed to patch ${rel}`);
    continue;
  }
  fs.writeFileSync(file, src);
  patched += 1;
  console.log(`[windows-hide] patched ${rel}`);
}

console.log(`[windows-hide] done (patched=${patched})`);
