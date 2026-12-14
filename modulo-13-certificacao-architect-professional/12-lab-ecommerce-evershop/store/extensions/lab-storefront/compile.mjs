import path from "node:path";
import { createRequire } from "node:module";
import { fileURLToPath, pathToFileURL } from "node:url";

const root = path.dirname(fileURLToPath(import.meta.url));
const require = createRequire(import.meta.url);
const evershopRoot = path.dirname(
  require.resolve("@evershop/evershop/package.json"),
);
const { compileSwc } = await import(
  pathToFileURL(
    path.join(evershopRoot, "dist/bin/lib/watch/compileSwc.js"),
  ).href,
);

await compileSwc(path.join(root, "src"), path.join(root, "dist"));
console.log("lab-storefront dist OK");
