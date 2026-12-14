/**
 * EverShop 2.4 server build embeds absolute Windows paths in chunk import():
 *   import("../../C:\Users\...\12-lab-...\buildchunks\x.js")
 * `\12` is an illegal octal escape in ESM strict mode → admin SSR blank page.
 * Rewrite to relative ../../buildchunks/...
 */
import { readdir, readFile, writeFile } from "node:fs/promises";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const storeRoot = join(fileURLToPath(new URL(".", import.meta.url)), "..");
const buildRoot = join(storeRoot, ".evershop", "build");
const re =
  /import\("\.\.\/\.\.\/C:[^"]*?[\\/]\.evershop[\\/]buildchunks[\\/]([^"]+)"\)/g;

async function walk(dir, out = []) {
  let entries;
  try {
    entries = await readdir(dir, { withFileTypes: true });
  } catch {
    return out;
  }
  for (const e of entries) {
    const p = join(dir, e.name);
    if (e.isDirectory()) await walk(p, out);
    else if (e.name === "index.js") out.push(p);
  }
  return out;
}

const files = await walk(buildRoot);
let fixed = 0;
for (const file of files) {
  const src = await readFile(file, "utf8");
  if (!re.test(src)) continue;
  re.lastIndex = 0;
  const next = src.replace(re, 'import("../../buildchunks/$1")');
  if (next !== src) {
    await writeFile(file, next, "utf8");
    fixed += 1;
    console.log(`[fix-windows-chunk-imports] ${file}`);
  }
}
console.log(`[fix-windows-chunk-imports] files=${fixed}`);
